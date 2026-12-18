package com.mcquest.service;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.ComputedReward;
import com.mcquest.model.ObjectiveSpec;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardItemSpec;
import com.mcquest.model.RewardSpec;
import com.mcquest.storage.DatabaseManager;
import com.mcquest.storage.SqliteQuestRepository;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class RewardClaimServiceTest {

    @Test
    void preventsDoubleClaimAcrossConcurrentThreads(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("claim-race.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            RewardClaimService claimService = new RewardClaimService(repo);

            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T02:00:00Z");
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "daily_woodcutter",
                    QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "OAK_LOG", 32, 32,
                    QuestStatus.COMPLETED, null, now, now, null
            )));
            PlayerQuest quest = inserted.get(0);
            PlayerSession session = new PlayerSession(
                    uuid,
                    PlayerProfile.initial(uuid, "SteveVN", now),
                    "daily:2026-12-19",
                    "weekly:2026-W51",
                    inserted,
                    List.of(),
                    PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                    PlayerCycleState.empty(uuid, "weekly:2026-W51")
            );
            QuestDefinition def = new QuestDefinition(
                    "daily_woodcutter", "Woodcutter", "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "OAK_LOG", 32),
                    new RewardSpec(200, 200, List.of(new RewardItemSpec("DIAMOND", 1)), List.of())
            );
            ComputedReward reward = new ComputedReward(200.0, 1.0, List.of(new RewardItemSpec("DIAMOND", 1)), List.of());

            AtomicInteger deliveries = new AtomicInteger(0);
            int threads = 8;
            ExecutorService pool = Executors.newFixedThreadPool(threads);
            CountDownLatch ready = new CountDownLatch(threads);
            CountDownLatch go = new CountDownLatch(1);
            List<Callable<RewardClaimService.ClaimResult>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    go.await();
                    return claimService.claim(
                            session,
                            quest,
                            def,
                            "SteveVN",
                            reward,
                            (d, q, r) -> {
                                Thread.sleep(25);
                                deliveries.incrementAndGet();
                            },
                            null,
                            now
                    );
                });
            }
            List<Future<RewardClaimService.ClaimResult>> futures = new ArrayList<>();
            for (var task : tasks) {
                futures.add(pool.submit(task));
            }
            ready.await();
            go.countDown();

            int successCount = 0;
            for (var f : futures) {
                if (f.get().status() == RewardClaimService.ClaimOutcomeStatus.SUCCESS) {
                    successCount++;
                }
            }
            pool.shutdown();

            assertEquals(1, successCount);
            assertEquals(1, deliveries.get());
            assertEquals(QuestStatus.CLAIMED, repo.findQuests(uuid, "daily:2026-12-19").get(0).status());
        }
    }

    @Test
    void leavesStuckClaimForAdminReconciliationAndBlocksCommandInjection(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("reconcile.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            RewardClaimService claimService = new RewardClaimService(repo);

            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T02:00:00Z");
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "daily_cmd",
                    QuestDifficulty.HARD, ObjectiveType.KILL_MOB, "ZOMBIE", 10, 10,
                    QuestStatus.COMPLETED, null, now, now, null
            )));
            PlayerQuest quest = inserted.get(0);
            QuestDefinition def = new QuestDefinition(
                    "daily_cmd", "CmdQuest", "Desc", QuestCycleType.DAILY, QuestDifficulty.HARD, 10,
                    new ObjectiveSpec(ObjectiveType.KILL_MOB, "", "ZOMBIE", 10),
                    new RewardSpec(0, 0, List.of(), List.of("eco give %player% 100"))
            );
            ComputedReward reward = new ComputedReward(0, 1.0, List.of(), List.of("eco give %player% 100"));

            // Reject unsafe player names before touching DB
            var unsafe1 = claimService.claim(null, quest, def, "Bad;op me", reward, (d, q, r) -> {}, null, now);
            assertEquals(RewardClaimService.ClaimOutcomeStatus.UNSAFE_PLAYER_NAME, unsafe1.status());
            var unsafe2 = claimService.claim(null, quest, def, "TooLongPlayerName17", reward, (d, q, r) -> {}, null, now);
            assertEquals(RewardClaimService.ClaimOutcomeStatus.UNSAFE_PLAYER_NAME, unsafe2.status());

            // Simulate crash during reward delivery -> quest remains CLAIMING
            var crashAttempt = claimService.claim(null, quest, def, "SafePlayer_1", reward, (d, q, r) -> {
                throw new IllegalStateException("Simulated server crash mid-delivery");
            }, null, now);
            assertEquals(RewardClaimService.ClaimOutcomeStatus.DELIVERY_FAILED, crashAttempt.status());
            String token = crashAttempt.claimToken();
            assertNotNull(token);

            PlayerQuest stuckQuest = repo.findQuests(uuid, "daily:2026-12-19").get(0);
            assertEquals(QuestStatus.CLAIMING, stuckQuest.status());

            // Re-claiming a CLAIMING quest must NOT re-run delivery; it returns STUCK_CLAIMING
            AtomicInteger retriedCount = new AtomicInteger(0);
            var secondAttempt = claimService.claim(null, stuckQuest, def, "SafePlayer_1", reward,
                    (d, q, r) -> retriedCount.incrementAndGet(), null, now);
            assertEquals(RewardClaimService.ClaimOutcomeStatus.STUCK_CLAIMING, secondAttempt.status());
            assertEquals(0, retriedCount.get());

            // Admin reconciles: first list pending, then retry to allow safe re-claim
            assertEquals(1, claimService.listPendingReconciliations().size());
            assertTrue(claimService.reconcileRetry(token, now));
            assertEquals(0, claimService.listPendingReconciliations().size());
            PlayerQuest resetQuest = repo.findQuests(uuid, "daily:2026-12-19").get(0);
            assertEquals(QuestStatus.COMPLETED, resetQuest.status());

            // Now player claims cleanly
            var finalAttempt = claimService.claim(null, resetQuest, def, "SafePlayer_1", reward,
                    (d, q, r) -> retriedCount.incrementAndGet(), null, now);
            assertEquals(RewardClaimService.ClaimOutcomeStatus.SUCCESS, finalAttempt.status());
            assertEquals(1, retriedCount.get());
        }
    }

    @Test
    void claimAsyncUsesDbAndMainExecutorsAndPreventsDoubleClaim(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("claim-async.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            RewardClaimService claimService = new RewardClaimService(repo);

            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T02:00:00Z");
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "daily_async",
                    QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "STONE", 10, 10,
                    QuestStatus.COMPLETED, null, now, now, null
            )));
            PlayerQuest quest = inserted.get(0);
            PlayerSession session = new PlayerSession(
                    uuid,
                    PlayerProfile.initial(uuid, "AsyncTester", now),
                    "daily:2026-12-19",
                    "weekly:2026-W51",
                    inserted,
                    List.of(),
                    PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                    PlayerCycleState.empty(uuid, "weekly:2026-W51")
            );
            QuestDefinition def = new QuestDefinition(
                    "daily_async", "AsyncQuest", "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "STONE", 10),
                    new RewardSpec(150, 150, List.of(), List.of())
            );
            ComputedReward reward = new ComputedReward(150.0, 1.0, List.of(), List.of());

            ExecutorService dbExec = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-db-thread"));
            ExecutorService mainExec = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-main-thread"));
            try {
                AtomicReference<String> deliveryThread = new AtomicReference<>();
                AtomicInteger deliveries = new AtomicInteger(0);

                CompletableFuture<RewardClaimService.ClaimResult> f1 = claimService.claimAsync(
                        session, quest, def, "AsyncTester", reward,
                        (d, q, r) -> {
                            deliveryThread.set(Thread.currentThread().getName());
                            deliveries.incrementAndGet();
                        },
                        r -> null,
                        () -> true,
                        dbExec,
                        mainExec,
                        now
                );
                CompletableFuture<RewardClaimService.ClaimResult> f2 = claimService.claimAsync(
                        session, quest, def, "AsyncTester", reward,
                        (d, q, r) -> deliveries.incrementAndGet(),
                        r -> null,
                        () -> true,
                        dbExec,
                        mainExec,
                        now
                );

                RewardClaimService.ClaimResult r1 = f1.get();
                RewardClaimService.ClaimResult r2 = f2.get();

                assertEquals(RewardClaimService.ClaimOutcomeStatus.SUCCESS, r1.status());
                assertEquals(RewardClaimService.ClaimOutcomeStatus.IN_FLIGHT, r2.status());
                assertEquals("test-main-thread", deliveryThread.get());
                assertEquals(1, deliveries.get());
                assertEquals(QuestStatus.CLAIMED, repo.findQuests(uuid, "daily:2026-12-19").get(0).status());
            } finally {
                dbExec.shutdownNow();
                mainExec.shutdownNow();
            }
        }
    }

    @Test
    void claimAsyncRollsBackOnDisconnectBeforeDeliveryAndKeepsClaimingOnException(@TempDir Path dir) throws Exception {
        try (DatabaseManager db = new DatabaseManager(dir.resolve("claim-async-abort.db"))) {
            db.initialize();
            SqliteQuestRepository repo = new SqliteQuestRepository(db);
            RewardClaimService claimService = new RewardClaimService(repo);

            UUID uuid = UUID.randomUUID();
            Instant now = Instant.parse("2026-12-19T02:00:00Z");
            List<PlayerQuest> inserted = repo.insertQuests(List.of(new PlayerQuest(
                    0L, uuid, "daily:2026-12-19", QuestCycleType.DAILY, "daily_abort",
                    QuestDifficulty.EASY, ObjectiveType.BREAK_BLOCK, "STONE", 10, 10,
                    QuestStatus.COMPLETED, null, now, now, null
            )));
            PlayerQuest quest = inserted.get(0);
            PlayerSession session = new PlayerSession(
                    uuid,
                    PlayerProfile.initial(uuid, "OfflineSoon", now),
                    "daily:2026-12-19",
                    "weekly:2026-W51",
                    inserted,
                    List.of(),
                    PlayerCycleState.empty(uuid, "daily:2026-12-19"),
                    PlayerCycleState.empty(uuid, "weekly:2026-W51")
            );
            QuestDefinition def = new QuestDefinition(
                    "daily_abort", "AbortQuest", "Desc", QuestCycleType.DAILY, QuestDifficulty.EASY, 10,
                    new ObjectiveSpec(ObjectiveType.BREAK_BLOCK, "", "STONE", 10),
                    new RewardSpec(100, 100, List.of(), List.of())
            );
            ComputedReward reward = new ComputedReward(100.0, 1.0, List.of(), List.of());

            ExecutorService dbExec = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-db-abort"));
            ExecutorService mainExec = Executors.newSingleThreadExecutor(r -> new Thread(r, "test-main-abort"));
            try {
                AtomicInteger deliveries = new AtomicInteger(0);
                var aborted = claimService.claimAsync(
                        session, quest, def, "OfflineSoon", reward,
                        (d, q, r) -> deliveries.incrementAndGet(),
                        null,
                        () -> false,
                        dbExec,
                        mainExec,
                        now
                ).get();
                assertEquals(RewardClaimService.ClaimOutcomeStatus.NOT_CLAIMABLE, aborted.status());
                assertEquals(0, deliveries.get());
                assertEquals(QuestStatus.COMPLETED, repo.findQuests(uuid, "daily:2026-12-19").get(0).status());
                assertEquals(QuestStatus.COMPLETED, session.dailyQuests().get(0).status());

                // When delivery actually throws, leave quest in CLAIMING for admin reconcile
                var failed = claimService.claimAsync(
                        session, session.dailyQuests().get(0), def, "OfflineSoon", reward,
                        (d, q, r) -> {
                            throw new IllegalStateException("Boom mid-delivery");
                        },
                        null,
                        () -> true,
                        dbExec,
                        mainExec,
                        now
                ).get();
                assertEquals(RewardClaimService.ClaimOutcomeStatus.DELIVERY_FAILED, failed.status());
                assertEquals(QuestStatus.CLAIMING, repo.findQuests(uuid, "daily:2026-12-19").get(0).status());
            } finally {
                dbExec.shutdownNow();
                mainExec.shutdownNow();
            }
        }
    }
}
