package com.ecoquest.service;

import com.ecoquest.model.PlayerCycleState;
import com.ecoquest.model.PlayerProfile;
import com.ecoquest.model.PlayerQuest;
import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Thread-safe in-memory snapshot and mutation container for an online player's quest state.
 */
public final class PlayerSession {
    private final UUID playerUuid;
    private PlayerProfile profile;
    private String dailyCycleKey;
    private String weeklyCycleKey;
    private List<PlayerQuest> dailyQuests;
    private List<PlayerQuest> weeklyQuests;
    private PlayerCycleState dailyState;
    private PlayerCycleState weeklyState;
    private int pendingPlaytimeSeconds;

    public PlayerSession(
            UUID playerUuid,
            PlayerProfile profile,
            String dailyCycleKey,
            String weeklyCycleKey,
            List<PlayerQuest> dailyQuests,
            List<PlayerQuest> weeklyQuests,
            PlayerCycleState dailyState,
            PlayerCycleState weeklyState
    ) {
        this.playerUuid = playerUuid;
        this.profile = profile;
        this.dailyCycleKey = dailyCycleKey;
        this.weeklyCycleKey = weeklyCycleKey;
        this.dailyQuests = new ArrayList<>(dailyQuests);
        this.weeklyQuests = new ArrayList<>(weeklyQuests);
        this.dailyState = dailyState;
        this.weeklyState = weeklyState;
    }

    public synchronized UUID playerUuid() {
        return playerUuid;
    }

    public synchronized PlayerProfile profile() {
        return profile;
    }

    public synchronized void setProfile(PlayerProfile profile) {
        this.profile = profile;
    }

    public synchronized String dailyCycleKey() {
        return dailyCycleKey;
    }

    public synchronized String weeklyCycleKey() {
        return weeklyCycleKey;
    }

    public synchronized List<PlayerQuest> dailyQuests() {
        return List.copyOf(dailyQuests);
    }

    public synchronized List<PlayerQuest> weeklyQuests() {
        return List.copyOf(weeklyQuests);
    }

    public synchronized List<PlayerQuest> allCycleQuests() {
        List<PlayerQuest> all = new ArrayList<>(dailyQuests.size() + weeklyQuests.size());
        all.addAll(dailyQuests);
        all.addAll(weeklyQuests);
        return List.copyOf(all);
    }

    public synchronized PlayerCycleState cycleState(QuestCycleType cycleType) {
        return cycleType == QuestCycleType.DAILY ? dailyState : weeklyState;
    }

    public synchronized void replaceCycle(
            QuestCycleType cycleType,
            String cycleKey,
            List<PlayerQuest> quests,
            PlayerCycleState state
    ) {
        if (cycleType == QuestCycleType.DAILY) {
            this.dailyCycleKey = cycleKey;
            this.dailyQuests = new ArrayList<>(quests);
            this.dailyState = state;
        } else {
            this.weeklyCycleKey = cycleKey;
            this.weeklyQuests = new ArrayList<>(quests);
            this.weeklyState = state;
        }
    }

    public synchronized void updateQuest(PlayerQuest updated) {
        List<PlayerQuest> targetList = updated.cycleType() == QuestCycleType.DAILY ? dailyQuests : weeklyQuests;
        for (int i = 0; i < targetList.size(); i++) {
            if (targetList.get(i).id() == updated.id()) {
                targetList.set(i, updated);
                return;
            }
        }
    }

    public synchronized int countCompletedOrClaimedDaily() {
        int count = 0;
        for (PlayerQuest q : dailyQuests) {
            if (q.status() == QuestStatus.COMPLETED
                    || q.status() == QuestStatus.CLAIMING
                    || q.status() == QuestStatus.CLAIMED) {
                count++;
            }
        }
        return count;
    }

    public synchronized int countUnclaimed() {
        int count = 0;
        for (PlayerQuest q : dailyQuests) {
            if (q.status() == QuestStatus.COMPLETED) count++;
        }
        for (PlayerQuest q : weeklyQuests) {
            if (q.status() == QuestStatus.COMPLETED) count++;
        }
        return count;
    }

    public synchronized int totalClaimsInCurrentCycles() {
        return dailyState.claimsCount() + weeklyState.claimsCount();
    }

    public synchronized void incrementClaimsCount(QuestCycleType cycleType) {
        if (cycleType == QuestCycleType.DAILY) {
            dailyState = new PlayerCycleState(playerUuid, dailyCycleKey, dailyState.rerollsUsed(), dailyState.claimsCount() + 1);
        } else {
            weeklyState = new PlayerCycleState(playerUuid, weeklyCycleKey, weeklyState.rerollsUsed(), weeklyState.claimsCount() + 1);
        }
    }

    public synchronized int addPlaytimeSecondsAndDrainMinutes(int deltaSeconds) {
        pendingPlaytimeSeconds += Math.max(0, deltaSeconds);
        int minutes = pendingPlaytimeSeconds / 60;
        pendingPlaytimeSeconds %= 60;
        return minutes;
    }
}
