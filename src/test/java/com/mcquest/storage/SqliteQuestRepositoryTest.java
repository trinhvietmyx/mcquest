package com.mcquest.storage;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.LeaderboardEntry;
import com.mcquest.model.PlayerPreferences;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class SqliteQuestRepositoryTest {

    @Test
    void migrationIsIdempotentAndWalEnabled(@TempDir Path dir) throws Exception {
        Path dbFile = dir.resolve("mcquest.db");
        try (DatabaseManager db = new DatabaseManager(dbFile)) {
            db.initialize();
            // Running migration again must be idempotent
            new SchemaMigrator().migrate(db.connection());

            try (Statement st = db.connection().createStatement();
                 ResultSet rs = st.executeQuery("PRAGMA journal_mode;")) {
                assertTrue(rs.next());
                assertEquals("wal", rs.getString(1).toLowerCase());
            }
            try (Statement st = db.connection().createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM schema_migrations WHERE version IN (1, 2);")) {
                assertTrue(rs.next());
                assertEquals(2, rs.getInt(1));
            }
        }
    }

    @Test
    void persistsPreferencesQueriesLeaderboardAndUpdatesClaimsOnReconcile(@TempDir Path dir) throws Exception {
        Path dbFile = dir.resolve("mcquest.db");
        Instant now = Instant.parse("2026-12-25T01:00:00Z");
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();

        try (DatabaseManager db = new DatabaseManager(dbFile)) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);

            // Preferences round-trip
            PlayerPreferences prefs = repo.loadOrCreatePreferences(u1, now);
            assertTrue(prefs.soundEnabled());
            assertTrue(prefs.bossbarEnabled());
            repo.savePreferences(prefs.withSoundEnabled(false, now).withBossbarEnabled(false, now));
            PlayerPreferences reloaded = repo.loadOrCreatePreferences(u1, now.plusSeconds(10));
            assertFalse(reloaded.soundEnabled());
            assertFalse(reloaded.bossbarEnabled());

            // Leaderboard ordering (streak vs completed)
            repo.saveProfile(new PlayerProfile(u1, "Alice", 5, 9, "daily:2026-12-24", 12, now));
            repo.saveProfile(new PlayerProfile(u2, "Bob", 2, 4, "daily:2026-12-24", 30, now));
            List<LeaderboardEntry> byStreak = repo.findTopPlayers(QuestRepository.LeaderboardMetric.STREAK, 10);
            assertEquals(2, byStreak.size());
            assertEquals("Alice", byStreak.get(0).playerName());
            assertEquals(1, byStreak.get(0).rank());
            List<LeaderboardEntry> byCompleted = repo.findTopPlayers(QuestRepository.LeaderboardMetric.COMPLETED, 10);
            assertEquals("Bob", byCompleted.get(0).playerName());
            assertEquals(1, byCompleted.get(0).rank());

            // reconcileMarkDelivered increments claims_count
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, u1, "daily:2026-12-25", QuestCycleType.DAILY,
                    "daily_woodcutter", QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK,
                    "OAK_LOG", 32, 32, QuestStatus.COMPLETED, null, now, now, null
            )));
            long rowId = inserted.get(0).id();
            var started = repo.tryBeginClaim(rowId, u1, "Alice", "tok-rec-1", 100.0, "", "", now);
            assertEquals(QuestRepository.ClaimStartStatus.STARTED, started.status());
            assertTrue(repo.reconcileMarkDelivered("tok-rec-1", now.plusSeconds(5)));
            assertEquals(1, repo.getOrCreateCycleState(u1, "daily:2026-12-25").claimsCount());
        }
    }

    @Test
    void rejectsInvalidBackupHeaderOnRestore(@TempDir Path dir) throws Exception {
        Path dbFile = dir.resolve("mcquest.db");
        Path badBackup = Files.writeString(dir.resolve("corrupt.db"), "not a sqlite database");
        try (DatabaseManager db = new DatabaseManager(dbFile)) {
            db.initialize();
            assertThrows(IOException.class, () -> db.restoreFrom(badBackup));
        }
    }

    @Test
    void backupAndRestorePreservesProfilesAndQuests(@TempDir Path dir) throws Exception {
        Path dbFile = dir.resolve("mcquest.db");
        Path backupFile = dir.resolve("backups").resolve("backup.db");
        UUID playerUuid = UUID.randomUUID();
        Instant now = Instant.parse("2026-12-19T01:00:00Z");

        try (DatabaseManager db = new DatabaseManager(dbFile)) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);

            PlayerProfile profile = repo.loadOrCreateProfile(playerUuid, "SteveVN", now);
            repo.saveProfile(new PlayerProfile(
                    profile.playerUuid(), "SteveVN", 5, 8, "daily:2026-12-18", 12, now
            ));
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, playerUuid, "daily:2026-12-19", QuestCycleType.DAILY,
                    "daily_woodcutter", QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK,
                    "OAK_LOG", 32, 17, QuestStatus.ACTIVE, null, now, null, null
            )));
            assertEquals(1, inserted.size());
            assertTrue(inserted.get(0).id() > 0);

            repo.backupTo(backupFile);

            // Corrupt/clear live DB
            repo.deleteAllQuests(playerUuid);
            repo.saveProfile(PlayerProfile.initial(playerUuid, "ResetName", now));
            assertTrue(repo.findQuests(playerUuid, "daily:2026-12-19").isEmpty());

            // Restore from backup
            repo.restoreFrom(backupFile);

            PlayerProfile restoredProfile = repo.findProfile(playerUuid).orElseThrow();
            assertEquals("SteveVN", restoredProfile.playerName());
            assertEquals(5, restoredProfile.streakCount());
            assertEquals(12, restoredProfile.totalCompleted());

            List<PlayerQuest> restoredQuests = repo.findQuests(playerUuid, "daily:2026-12-19");
            assertEquals(1, restoredQuests.size());
            assertEquals(17, restoredQuests.get(0).progress());
            db.flushAndClose(Duration.ofSeconds(2));
        }
    }

    @Test
    void prunesOldBackupsKeepingNewest(@TempDir Path dir) throws Exception {
        Path b1 = Files.writeString(dir.resolve("mcquest-backup-20261201-010000.db"), "1");
        Path b2 = Files.writeString(dir.resolve("mcquest-backup-20261202-010000.db"), "2");
        Path b3 = Files.writeString(dir.resolve("mcquest-backup-20261203-010000.db"), "3");
        Path unrelated = Files.writeString(dir.resolve("notes.txt"), "keep");

        int deleted = DatabaseManager.pruneOldBackups(dir, 2);
        assertEquals(1, deleted);
        assertFalse(Files.exists(b1));
        assertTrue(Files.exists(b2));
        assertTrue(Files.exists(b3));
        assertTrue(Files.exists(unrelated));
    }
}
