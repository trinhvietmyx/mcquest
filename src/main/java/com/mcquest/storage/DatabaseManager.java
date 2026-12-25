package com.mcquest.storage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Manages the SQLite WAL connection and dedicated single-thread async persistence executor.
 */
public final class DatabaseManager implements AutoCloseable {
    private final Path dbPath;
    private final ExecutorService executor;
    private Connection connection;
    private volatile boolean closed = false;

    public DatabaseManager(Path dbPath) {
        this.dbPath = Objects.requireNonNull(dbPath, "dbPath").toAbsolutePath();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "mcquest-sqlite-worker");
            t.setDaemon(true);
            return t;
        });
    }

    public void initialize() throws SQLException {
        try {
            Path parent = dbPath.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Class.forName("org.sqlite.JDBC");
        } catch (IOException | ClassNotFoundException ex) {
            throw new IllegalStateException("Cannot initialize SQLite database directory/driver", ex);
        }
        openAndMigrate();
    }

    private synchronized void openAndMigrate() throws SQLException {
        if (connection != null && !connection.isClosed()) {
            return;
        }
        connection = DriverManager.getConnection("jdbc:sqlite:" + dbPath);
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL;");
            st.execute("PRAGMA synchronous=NORMAL;");
            st.execute("PRAGMA busy_timeout=5000;");
            st.execute("PRAGMA foreign_keys=ON;");
        }
        new SchemaMigrator().migrate(connection);
    }

    public synchronized Connection connection() throws SQLException {
        if (closed) {
            throw new IllegalStateException("DatabaseManager is already closed");
        }
        if (connection == null || connection.isClosed()) {
            openAndMigrate();
        }
        return connection;
    }

    public <T> CompletableFuture<T> supplyAsync(Callable<T> task) {
        if (closed) {
            return CompletableFuture.failedFuture(new IllegalStateException("DatabaseManager is closed"));
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                return task.call();
            } catch (Exception ex) {
                if (ex instanceof RuntimeException runtime) {
                    throw runtime;
                }
                throw new RuntimeException(ex);
            }
        }, executor);
    }

    public CompletableFuture<Void> runAsync(Runnable task) {
        if (closed) {
            return CompletableFuture.failedFuture(new IllegalStateException("DatabaseManager is closed"));
        }
        return CompletableFuture.runAsync(task, executor);
    }

    public void backupTo(Path destination) throws SQLException, IOException {
        Objects.requireNonNull(destination, "destination");
        Path absDest = destination.toAbsolutePath();
        if (absDest.getParent() != null) {
            Files.createDirectories(absDest.getParent());
        }
        Files.deleteIfExists(absDest);
        synchronized (this) {
            Connection conn = connection();
            String escaped = absDest.toString().replace("'", "''");
            try (Statement st = conn.createStatement()) {
                st.execute("VACUUM INTO '" + escaped + "'");
            }
        }
    }

    /**
     * Deletes oldest mcquest-backup-*.db files in backupDir so at most maxRetained remain.
     */
    public static int pruneOldBackups(Path backupDir, int maxRetained) throws IOException {
        if (maxRetained <= 0 || backupDir == null || !Files.isDirectory(backupDir)) {
            return 0;
        }
        List<Path> backups;
        try (Stream<Path> stream = Files.list(backupDir)) {
            backups = stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return name.startsWith("mcquest-backup-") && name.endsWith(".db");
                    })
                    .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                    .toList();
        }
        int deleted = 0;
        for (int i = maxRetained; i < backups.size(); i++) {
            Files.deleteIfExists(backups.get(i));
            deleted++;
        }
        return deleted;
    }

    private static final byte[] SQLITE_MAGIC = "SQLite format 3\0".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

    public void restoreFrom(Path source) throws SQLException, IOException {
        Objects.requireNonNull(source, "source");
        if (!Files.exists(source)) {
            throw new IOException("Backup file does not exist: " + source);
        }
        validateSqliteHeader(source);
        synchronized (this) {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
            connection = null;
            Files.deleteIfExists(Path.of(dbPath + "-wal"));
            Files.deleteIfExists(Path.of(dbPath + "-shm"));
            Files.copy(source, dbPath, StandardCopyOption.REPLACE_EXISTING);
            openAndMigrate();
        }
    }

    private static void validateSqliteHeader(Path source) throws IOException {
        if (Files.size(source) < SQLITE_MAGIC.length) {
            throw new IOException("Backup file is too small to be a valid SQLite database: " + source);
        }
        byte[] header = new byte[SQLITE_MAGIC.length];
        try (var in = Files.newInputStream(source)) {
            int read = in.readNBytes(header, 0, header.length);
            if (read != SQLITE_MAGIC.length || !java.util.Arrays.equals(header, SQLITE_MAGIC)) {
                throw new IOException("Backup file does not have a valid SQLite header: " + source);
            }
        }
    }

    public Path dbPath() {
        return dbPath;
    }

    public void flushAndClose(Duration timeout) {
        closed = true;
        executor.shutdown();
        try {
            if (!executor.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
        synchronized (this) {
            if (connection != null) {
                try {
                    if (!connection.isClosed()) {
                        try (Statement st = connection.createStatement()) {
                            st.execute("PRAGMA wal_checkpoint(TRUNCATE);");
                        } catch (SQLException ignored) {
                        }
                        connection.close();
                    }
                } catch (SQLException ignored) {
                } finally {
                    connection = null;
                }
            }
        }
    }

    @Override
    public void close() {
        flushAndClose(Duration.ofSeconds(5));
    }
}
