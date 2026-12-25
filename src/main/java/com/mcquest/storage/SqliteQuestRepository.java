package com.mcquest.storage;

import com.mcquest.api.ObjectiveType;
import com.mcquest.model.LeaderboardEntry;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerPreferences;
import com.mcquest.model.PlayerProfile;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDifficulty;
import com.mcquest.model.QuestStatus;
import com.mcquest.model.RewardLedgerEntry;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * SQLite WAL implementation of {@link QuestRepository}.
 */
public final class SqliteQuestRepository implements QuestRepository {
    private final DatabaseManager databaseManager;

    public SqliteQuestRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager");
    }

    @Override
    public synchronized PlayerProfile loadOrCreateProfile(UUID playerUuid, String playerName, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            Optional<PlayerProfile> existing = findProfileInternal(conn, playerUuid);
            if (existing.isPresent()) {
                PlayerProfile profile = existing.get();
                if (!profile.playerName().equals(playerName)) {
                    PlayerProfile updated = new PlayerProfile(
                            profile.playerUuid(),
                            playerName,
                            profile.streakCount(),
                            profile.bestStreak(),
                            profile.lastCompletedDailyCycle(),
                            profile.totalCompleted(),
                            now
                    );
                    saveProfileInternal(conn, updated);
                    return updated;
                }
                return profile;
            }
            PlayerProfile created = PlayerProfile.initial(playerUuid, playerName, now);
            saveProfileInternal(conn, created);
            return created;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to load/create profile for " + playerUuid, ex);
        }
    }

    @Override
    public synchronized Optional<PlayerProfile> findProfile(UUID playerUuid) {
        try {
            return findProfileInternal(databaseManager.connection(), playerUuid);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to find profile " + playerUuid, ex);
        }
    }

    @Override
    public synchronized void saveProfile(PlayerProfile profile) {
        try {
            saveProfileInternal(databaseManager.connection(), profile);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to save profile " + profile.playerUuid(), ex);
        }
    }

    @Override
    public synchronized PlayerPreferences loadOrCreatePreferences(UUID playerUuid, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT sound_enabled, bossbar_enabled, updated_at
                    FROM player_preferences
                    WHERE player_uuid = ?
                    """)) {
                ps.setString(1, playerUuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new PlayerPreferences(
                                playerUuid,
                                rs.getInt(1) != 0,
                                rs.getInt(2) != 0,
                                Instant.parse(rs.getString(3))
                        );
                    }
                }
            }
            PlayerPreferences defaults = PlayerPreferences.defaults(playerUuid, now);
            savePreferencesInternal(conn, defaults);
            return defaults;
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to load/create preferences for " + playerUuid, ex);
        }
    }

    @Override
    public synchronized void savePreferences(PlayerPreferences preferences) {
        try {
            savePreferencesInternal(databaseManager.connection(), preferences);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to save preferences for " + preferences.playerUuid(), ex);
        }
    }

    @Override
    public synchronized List<LeaderboardEntry> findTopPlayers(LeaderboardMetric metric, int limit) {
        int clamped = Math.max(1, Math.min(limit, 50));
        String orderBy = metric == LeaderboardMetric.COMPLETED
                ? "total_completed DESC, streak_count DESC, best_streak DESC, player_name ASC"
                : "streak_count DESC, best_streak DESC, total_completed DESC, player_name ASC";
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT player_uuid, player_name, streak_count, best_streak, total_completed
                    FROM player_profiles
                    ORDER BY\s""" + orderBy + """

                    LIMIT ?
                    """)) {
                ps.setInt(1, clamped);
                try (ResultSet rs = ps.executeQuery()) {
                    List<LeaderboardEntry> list = new ArrayList<>();
                    int rank = 1;
                    while (rs.next()) {
                        list.add(new LeaderboardEntry(
                                rank++,
                                UUID.fromString(rs.getString(1)),
                                rs.getString(2),
                                rs.getInt(3),
                                rs.getInt(4),
                                rs.getInt(5)
                        ));
                    }
                    return list;
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to query leaderboard (" + metric + ")", ex);
        }
    }

    @Override
    public synchronized List<PlayerQuest> findQuests(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT id, player_uuid, cycle_key, cycle_type, quest_id, difficulty,
                           objective_type, target_key, target_amount, progress, status,
                           claim_token, assigned_at, completed_at, claimed_at
                    FROM player_quests
                    WHERE player_uuid = ? AND cycle_key = ?
                    ORDER BY id ASC
                    """)) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                try (ResultSet rs = ps.executeQuery()) {
                    List<PlayerQuest> list = new ArrayList<>();
                    while (rs.next()) {
                        list.add(mapQuest(rs));
                    }
                    return list;
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to query player quests", ex);
        }
    }

    @Override
    public synchronized List<PlayerQuest> findQuestsByStatus(UUID playerUuid, QuestStatus status) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT id, player_uuid, cycle_key, cycle_type, quest_id, difficulty,
                           objective_type, target_key, target_amount, progress, status,
                           claim_token, assigned_at, completed_at, claimed_at
                    FROM player_quests
                    WHERE player_uuid = ? AND status = ?
                    ORDER BY id ASC
                    """)) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, status.name());
                try (ResultSet rs = ps.executeQuery()) {
                    List<PlayerQuest> list = new ArrayList<>();
                    while (rs.next()) {
                        list.add(mapQuest(rs));
                    }
                    return list;
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to query quests by status", ex);
        }
    }

    @Override
    public synchronized List<PlayerQuest> insertQuests(List<PlayerQuest> quests) {
        if (quests.isEmpty()) {
            return List.of();
        }
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            List<PlayerQuest> inserted = new ArrayList<>(quests.size());
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO player_quests(
                        player_uuid, cycle_key, cycle_type, quest_id, difficulty,
                        objective_type, target_key, target_amount, progress, status,
                        claim_token, assigned_at, completed_at, claimed_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, Statement.RETURN_GENERATED_KEYS)) {
                for (PlayerQuest q : quests) {
                    ps.setString(1, q.playerUuid().toString());
                    ps.setString(2, q.cycleKey());
                    ps.setString(3, q.cycleType().name());
                    ps.setString(4, q.questId());
                    ps.setString(5, q.difficulty().name());
                    ps.setString(6, q.objectiveType().name());
                    ps.setString(7, q.targetKey());
                    ps.setInt(8, q.targetAmount());
                    ps.setInt(9, q.progress());
                    ps.setString(10, q.status().name());
                    ps.setString(11, q.claimToken());
                    ps.setString(12, q.assignedAt().toString());
                    ps.setString(13, q.completedAt() == null ? null : q.completedAt().toString());
                    ps.setString(14, q.claimedAt() == null ? null : q.claimedAt().toString());
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        long rowId = keys.next() ? keys.getLong(1) : q.id();
                        inserted.add(new PlayerQuest(
                                rowId, q.playerUuid(), q.cycleKey(), q.cycleType(), q.questId(),
                                q.difficulty(), q.objectiveType(), q.targetKey(), q.targetAmount(),
                                q.progress(), q.status(), q.claimToken(), q.assignedAt(),
                                q.completedAt(), q.claimedAt()
                        ));
                    }
                }
                conn.commit();
                return inserted;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to insert player quests", ex);
        }
    }

    @Override
    public synchronized void deleteActiveQuests(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM player_quests WHERE player_uuid = ? AND cycle_key = ? AND status = 'ACTIVE'")) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to delete active quests", ex);
        }
    }

    @Override
    public synchronized void deleteQuestsForCycle(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM player_quests WHERE player_uuid = ? AND cycle_key = ?")) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to delete cycle quests", ex);
        }
    }

    @Override
    public synchronized List<PlayerQuest> replaceActiveQuestsAndIncrementReroll(
            UUID playerUuid,
            String cycleKey,
            List<PlayerQuest> replacements
    ) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement deletePs = conn.prepareStatement(
                        "DELETE FROM player_quests WHERE player_uuid = ? AND cycle_key = ? AND status = 'ACTIVE'")) {
                    deletePs.setString(1, playerUuid.toString());
                    deletePs.setString(2, cycleKey);
                    deletePs.executeUpdate();
                }

                try (PreparedStatement insertPs = conn.prepareStatement("""
                        INSERT INTO player_quests(
                            player_uuid, cycle_key, cycle_type, quest_id, difficulty,
                            objective_type, target_key, target_amount, progress, status,
                            claim_token, assigned_at, completed_at, claimed_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """, Statement.RETURN_GENERATED_KEYS)) {
                    for (PlayerQuest q : replacements) {
                        insertPs.setString(1, q.playerUuid().toString());
                        insertPs.setString(2, q.cycleKey());
                        insertPs.setString(3, q.cycleType().name());
                        insertPs.setString(4, q.questId());
                        insertPs.setString(5, q.difficulty().name());
                        insertPs.setString(6, q.objectiveType().name());
                        insertPs.setString(7, q.targetKey());
                        insertPs.setInt(8, q.targetAmount());
                        insertPs.setInt(9, q.progress());
                        insertPs.setString(10, q.status().name());
                        insertPs.setString(11, q.claimToken());
                        insertPs.setString(12, q.assignedAt().toString());
                        insertPs.setString(13, q.completedAt() == null ? null : q.completedAt().toString());
                        insertPs.setString(14, q.claimedAt() == null ? null : q.claimedAt().toString());
                        insertPs.executeUpdate();
                    }
                }

                try (PreparedStatement statePs = conn.prepareStatement("""
                        INSERT INTO player_cycle_state(player_uuid, cycle_key, rerolls_used, claims_count)
                        VALUES (?, ?, 1, 0)
                        ON CONFLICT(player_uuid, cycle_key) DO UPDATE SET rerolls_used = rerolls_used + 1
                        """)) {
                    statePs.setString(1, playerUuid.toString());
                    statePs.setString(2, cycleKey);
                    statePs.executeUpdate();
                }

                List<PlayerQuest> updated = new ArrayList<>();
                try (PreparedStatement selectPs = conn.prepareStatement("""
                        SELECT id, player_uuid, cycle_key, cycle_type, quest_id, difficulty,
                               objective_type, target_key, target_amount, progress, status,
                               claim_token, assigned_at, completed_at, claimed_at
                        FROM player_quests
                        WHERE player_uuid = ? AND cycle_key = ?
                        ORDER BY id ASC
                        """)) {
                    selectPs.setString(1, playerUuid.toString());
                    selectPs.setString(2, cycleKey);
                    try (ResultSet rs = selectPs.executeQuery()) {
                        while (rs.next()) {
                            updated.add(mapQuest(rs));
                        }
                    }
                }

                conn.commit();
                return updated;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to atomically reroll active quests", ex);
        }
    }

    @Override
    public synchronized void deleteAllQuests(UUID playerUuid) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM player_quests WHERE player_uuid = ?")) {
                    ps.setString(1, playerUuid.toString());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM player_cycle_state WHERE player_uuid = ?")) {
                    ps.setString(1, playerUuid.toString());
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to delete all quests for " + playerUuid, ex);
        }
    }

    @Override
    public synchronized void updateQuestProgress(long questRowId, int progress, QuestStatus status, Instant completedAt) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    UPDATE player_quests
                    SET progress = ?, status = ?, completed_at = COALESCE(completed_at, ?)
                    WHERE id = ? AND status IN ('ACTIVE', 'COMPLETED')
                    """)) {
                ps.setInt(1, progress);
                ps.setString(2, status.name());
                ps.setString(3, completedAt == null ? null : completedAt.toString());
                ps.setLong(4, questRowId);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to update progress for quest row " + questRowId, ex);
        }
    }

    @Override
    public synchronized PlayerCycleState getOrCreateCycleState(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR IGNORE INTO player_cycle_state(player_uuid, cycle_key, rerolls_used, claims_count) VALUES (?, ?, 0, 0)")) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT rerolls_used, claims_count FROM player_cycle_state WHERE player_uuid = ? AND cycle_key = ?")) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return new PlayerCycleState(playerUuid, cycleKey, rs.getInt(1), rs.getInt(2));
                    }
                }
            }
            return PlayerCycleState.empty(playerUuid, cycleKey);
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to get cycle state", ex);
        }
    }

    @Override
    public synchronized void incrementRerollsUsed(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    INSERT INTO player_cycle_state(player_uuid, cycle_key, rerolls_used, claims_count)
                    VALUES (?, ?, 1, 0)
                    ON CONFLICT(player_uuid, cycle_key) DO UPDATE SET rerolls_used = rerolls_used + 1
                    """)) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to increment rerolls used", ex);
        }
    }

    @Override
    public synchronized void resetCycleState(UUID playerUuid, String cycleKey) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "DELETE FROM player_cycle_state WHERE player_uuid = ? AND cycle_key = ?")) {
                ps.setString(1, playerUuid.toString());
                ps.setString(2, cycleKey);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to reset cycle state", ex);
        }
    }

    @Override
    public synchronized ClaimStartOutcome tryBeginClaim(
            long questRowId,
            UUID playerUuid,
            String playerName,
            String claimToken,
            double moneyAmount,
            String itemsSummary,
            String commandsSummary,
            Instant now
    ) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                String currentStatus = null;
                String existingToken = null;
                String questId = null;
                String cycleKey = null;

                try (PreparedStatement select = conn.prepareStatement(
                        "SELECT status, claim_token, quest_id, cycle_key FROM player_quests WHERE id = ? AND player_uuid = ?")) {
                    select.setLong(1, questRowId);
                    select.setString(2, playerUuid.toString());
                    try (ResultSet rs = select.executeQuery()) {
                        if (!rs.next()) {
                            conn.rollback();
                            return new ClaimStartOutcome(ClaimStartStatus.ALREADY_IN_PROGRESS_OR_CLAIMED, null);
                        }
                        currentStatus = rs.getString(1);
                        existingToken = rs.getString(2);
                        questId = rs.getString(3);
                        cycleKey = rs.getString(4);
                    }
                }

                if ("CLAIMING".equals(currentStatus)) {
                    conn.rollback();
                    return new ClaimStartOutcome(ClaimStartStatus.STUCK_CLAIMING, existingToken);
                }
                if (!"COMPLETED".equals(currentStatus)) {
                    conn.rollback();
                    return new ClaimStartOutcome(ClaimStartStatus.ALREADY_IN_PROGRESS_OR_CLAIMED, existingToken);
                }

                try (PreparedStatement update = conn.prepareStatement("""
                        UPDATE player_quests
                        SET status = 'CLAIMING', claim_token = ?
                        WHERE id = ? AND player_uuid = ? AND status = 'COMPLETED'
                        """)) {
                    update.setString(1, claimToken);
                    update.setLong(2, questRowId);
                    update.setString(3, playerUuid.toString());
                    int updated = update.executeUpdate();
                    if (updated != 1) {
                        conn.rollback();
                        return new ClaimStartOutcome(ClaimStartStatus.ALREADY_IN_PROGRESS_OR_CLAIMED, null);
                    }
                }

                try (PreparedStatement insertLedger = conn.prepareStatement("""
                        INSERT INTO reward_ledger(
                            claim_token, player_uuid, player_name, quest_row_id, quest_id, cycle_key,
                            money_amount, items_summary, commands_summary, status, error_message, created_at, updated_at
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING', NULL, ?, ?)
                        """)) {
                    insertLedger.setString(1, claimToken);
                    insertLedger.setString(2, playerUuid.toString());
                    insertLedger.setString(3, playerName);
                    insertLedger.setLong(4, questRowId);
                    insertLedger.setString(5, questId);
                    insertLedger.setString(6, cycleKey);
                    insertLedger.setDouble(7, moneyAmount);
                    insertLedger.setString(8, itemsSummary == null ? "" : itemsSummary);
                    insertLedger.setString(9, commandsSummary == null ? "" : commandsSummary);
                    insertLedger.setString(10, now.toString());
                    insertLedger.setString(11, now.toString());
                    insertLedger.executeUpdate();
                }

                conn.commit();
                return new ClaimStartOutcome(ClaimStartStatus.STARTED, claimToken);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to start atomic claim for quest row " + questRowId, ex);
        }
    }

    @Override
    public synchronized void completeClaimSuccess(long questRowId, String claimToken, UUID playerUuid, String cycleKey, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE player_quests SET status = 'CLAIMED', claimed_at = ? WHERE id = ? AND claim_token = ?")) {
                    ps.setString(1, now.toString());
                    ps.setLong(2, questRowId);
                    ps.setString(3, claimToken);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE reward_ledger SET status = 'DELIVERED', updated_at = ? WHERE claim_token = ?")) {
                    ps.setString(1, now.toString());
                    ps.setString(2, claimToken);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("""
                        INSERT INTO player_cycle_state(player_uuid, cycle_key, rerolls_used, claims_count)
                        VALUES (?, ?, 0, 1)
                        ON CONFLICT(player_uuid, cycle_key) DO UPDATE SET claims_count = claims_count + 1
                        """)) {
                    ps.setString(1, playerUuid.toString());
                    ps.setString(2, cycleKey);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to finalize claim " + claimToken, ex);
        }
    }

    @Override
    public synchronized void recordClaimFailure(String claimToken, String errorMessage, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement(
                    "UPDATE reward_ledger SET status = 'FAILED', error_message = ?, updated_at = ? WHERE claim_token = ?")) {
                ps.setString(1, errorMessage);
                ps.setString(2, now.toString());
                ps.setString(3, claimToken);
                ps.executeUpdate();
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to record claim failure " + claimToken, ex);
        }
    }

    @Override
    public synchronized List<RewardLedgerEntry> listPendingClaims() {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT rl.claim_token, rl.player_uuid, rl.player_name, rl.quest_row_id, rl.quest_id, rl.cycle_key,
                           rl.money_amount, rl.items_summary, rl.commands_summary, rl.status, rl.error_message,
                           rl.created_at, rl.updated_at
                    FROM reward_ledger rl
                    JOIN player_quests pq ON pq.id = rl.quest_row_id
                    WHERE pq.status = 'CLAIMING'
                    ORDER BY rl.created_at ASC
                    """)) {
                try (ResultSet rs = ps.executeQuery()) {
                    List<RewardLedgerEntry> list = new ArrayList<>();
                    while (rs.next()) {
                        list.add(mapLedger(rs));
                    }
                    return list;
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to list pending claims", ex);
        }
    }

    @Override
    public synchronized Optional<RewardLedgerEntry> findLedgerEntry(String claimToken) {
        try {
            Connection conn = databaseManager.connection();
            try (PreparedStatement ps = conn.prepareStatement("""
                    SELECT claim_token, player_uuid, player_name, quest_row_id, quest_id, cycle_key,
                           money_amount, items_summary, commands_summary, status, error_message,
                           created_at, updated_at
                    FROM reward_ledger
                    WHERE claim_token = ?
                    """)) {
                ps.setString(1, claimToken);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.of(mapLedger(rs));
                    }
                    return Optional.empty();
                }
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to find ledger entry " + claimToken, ex);
        }
    }

    @Override
    public synchronized boolean reconcileMarkDelivered(String claimToken, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                UUID playerUuid = null;
                String cycleKey = null;
                try (PreparedStatement select = conn.prepareStatement(
                        "SELECT player_uuid, cycle_key FROM player_quests WHERE claim_token = ? AND status = 'CLAIMING'")) {
                    select.setString(1, claimToken);
                    try (ResultSet rs = select.executeQuery()) {
                        if (rs.next()) {
                            playerUuid = UUID.fromString(rs.getString(1));
                            cycleKey = rs.getString(2);
                        }
                    }
                }
                if (playerUuid == null || cycleKey == null) {
                    conn.rollback();
                    return false;
                }
                int updatedRows;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE player_quests SET status = 'CLAIMED', claimed_at = ? WHERE claim_token = ? AND status = 'CLAIMING'")) {
                    ps.setString(1, now.toString());
                    ps.setString(2, claimToken);
                    updatedRows = ps.executeUpdate();
                }
                if (updatedRows == 0) {
                    conn.rollback();
                    return false;
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE reward_ledger SET status = 'RECONCILED_DELIVERED', updated_at = ? WHERE claim_token = ?")) {
                    ps.setString(1, now.toString());
                    ps.setString(2, claimToken);
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement("""
                        INSERT INTO player_cycle_state(player_uuid, cycle_key, rerolls_used, claims_count)
                        VALUES (?, ?, 0, 1)
                        ON CONFLICT(player_uuid, cycle_key) DO UPDATE SET claims_count = claims_count + 1
                        """)) {
                    ps.setString(1, playerUuid.toString());
                    ps.setString(2, cycleKey);
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to mark claim delivered: " + claimToken, ex);
        }
    }

    @Override
    public synchronized boolean reconcileRetry(String claimToken, Instant now) {
        try {
            Connection conn = databaseManager.connection();
            boolean prev = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                int updatedRows;
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE player_quests SET status = 'COMPLETED', claim_token = NULL WHERE claim_token = ? AND status = 'CLAIMING'")) {
                    ps.setString(1, claimToken);
                    updatedRows = ps.executeUpdate();
                }
                if (updatedRows == 0) {
                    conn.rollback();
                    return false;
                }
                try (PreparedStatement ps = conn.prepareStatement(
                        "UPDATE reward_ledger SET status = 'RECONCILED_RETRY', updated_at = ? WHERE claim_token = ?")) {
                    ps.setString(1, now.toString());
                    ps.setString(2, claimToken);
                    ps.executeUpdate();
                }
                conn.commit();
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prev);
            }
        } catch (SQLException ex) {
            throw new IllegalStateException("Failed to mark claim retry: " + claimToken, ex);
        }
    }

    @Override
    public synchronized void backupTo(Path destination) {
        try {
            databaseManager.backupTo(destination);
        } catch (SQLException | IOException ex) {
            throw new IllegalStateException("Database backup failed", ex);
        }
    }

    @Override
    public synchronized void restoreFrom(Path source) {
        try {
            databaseManager.restoreFrom(source);
        } catch (SQLException | IOException ex) {
            throw new IllegalStateException("Database restore failed", ex);
        }
    }

    private Optional<PlayerProfile> findProfileInternal(Connection conn, UUID playerUuid) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                SELECT player_uuid, player_name, streak_count, best_streak,
                       last_completed_daily_cycle, total_completed, updated_at
                FROM player_profiles
                WHERE player_uuid = ?
                """)) {
            ps.setString(1, playerUuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(new PlayerProfile(
                            UUID.fromString(rs.getString(1)),
                            rs.getString(2),
                            rs.getInt(3),
                            rs.getInt(4),
                            rs.getString(5),
                            rs.getInt(6),
                            Instant.parse(rs.getString(7))
                    ));
                }
                return Optional.empty();
            }
        }
    }

    private void saveProfileInternal(Connection conn, PlayerProfile profile) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                INSERT INTO player_profiles(
                    player_uuid, player_name, streak_count, best_streak,
                    last_completed_daily_cycle, total_completed, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(player_uuid) DO UPDATE SET
                    player_name = excluded.player_name,
                    streak_count = excluded.streak_count,
                    best_streak = excluded.best_streak,
                    last_completed_daily_cycle = excluded.last_completed_daily_cycle,
                    total_completed = excluded.total_completed,
                    updated_at = excluded.updated_at
                """)) {
            ps.setString(1, profile.playerUuid().toString());
            ps.setString(2, profile.playerName());
            ps.setInt(3, profile.streakCount());
            ps.setInt(4, profile.bestStreak());
            ps.setString(5, profile.lastCompletedDailyCycle());
            ps.setInt(6, profile.totalCompleted());
            ps.setString(7, profile.updatedAt().toString());
            ps.executeUpdate();
        }
    }

    private void savePreferencesInternal(Connection conn, PlayerPreferences preferences) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement("""
                INSERT INTO player_preferences(player_uuid, sound_enabled, bossbar_enabled, updated_at)
                VALUES (?, ?, ?, ?)
                ON CONFLICT(player_uuid) DO UPDATE SET
                    sound_enabled = excluded.sound_enabled,
                    bossbar_enabled = excluded.bossbar_enabled,
                    updated_at = excluded.updated_at
                """)) {
            ps.setString(1, preferences.playerUuid().toString());
            ps.setInt(2, preferences.soundEnabled() ? 1 : 0);
            ps.setInt(3, preferences.bossbarEnabled() ? 1 : 0);
            ps.setString(4, preferences.updatedAt().toString());
            ps.executeUpdate();
        }
    }

    private PlayerQuest mapQuest(ResultSet rs) throws SQLException {
        String completedAt = rs.getString("completed_at");
        String claimedAt = rs.getString("claimed_at");
        return new PlayerQuest(
                rs.getLong("id"),
                UUID.fromString(rs.getString("player_uuid")),
                rs.getString("cycle_key"),
                QuestCycleType.valueOf(rs.getString("cycle_type")),
                rs.getString("quest_id"),
                QuestDifficulty.valueOf(rs.getString("difficulty")),
                ObjectiveType.valueOf(rs.getString("objective_type")),
                rs.getString("target_key"),
                rs.getInt("target_amount"),
                rs.getInt("progress"),
                QuestStatus.valueOf(rs.getString("status")),
                rs.getString("claim_token"),
                Instant.parse(rs.getString("assigned_at")),
                completedAt == null ? null : Instant.parse(completedAt),
                claimedAt == null ? null : Instant.parse(claimedAt)
        );
    }

    private RewardLedgerEntry mapLedger(ResultSet rs) throws SQLException {
        return new RewardLedgerEntry(
                rs.getString("claim_token"),
                UUID.fromString(rs.getString("player_uuid")),
                rs.getString("player_name"),
                rs.getLong("quest_row_id"),
                rs.getString("quest_id"),
                rs.getString("cycle_key"),
                rs.getDouble("money_amount"),
                rs.getString("items_summary"),
                rs.getString("commands_summary"),
                rs.getString("status"),
                rs.getString("error_message"),
                Instant.parse(rs.getString("created_at")),
                Instant.parse(rs.getString("updated_at"))
        );
    }
}
