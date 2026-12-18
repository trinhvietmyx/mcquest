package com.mcquest.service;

import com.mcquest.config.McQuestConfig;
import com.mcquest.config.QuestPoolConfig;
import com.mcquest.model.PlayerCycleState;
import com.mcquest.model.PlayerQuest;
import com.mcquest.model.QuestCycleType;
import com.mcquest.model.QuestDefinition;
import com.mcquest.model.QuestStatus;
import com.mcquest.storage.QuestRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * Assigns weighted non-duplicate quests per cycle and handles bounded rerolls.
 */
public final class QuestAssignmentService {
    private final QuestRepository repository;
    private volatile CycleClock cycleClock;
    private final Random random;

    public QuestAssignmentService(QuestRepository repository, CycleClock cycleClock) {
        this(repository, cycleClock, new Random());
    }

    public QuestAssignmentService(QuestRepository repository, CycleClock cycleClock, Random random) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.cycleClock = Objects.requireNonNull(cycleClock, "cycleClock");
        this.random = Objects.requireNonNull(random, "random");
    }

    public void updateCycleClock(CycleClock cycleClock) {
        this.cycleClock = Objects.requireNonNull(cycleClock, "cycleClock");
    }

    public List<PlayerQuest> ensureCycleAssigned(
            UUID playerUuid,
            QuestCycleType cycleType,
            McQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        String cycleKey = cycleClock.cycleKey(cycleType, now);
        List<PlayerQuest> existing = repository.findQuests(playerUuid, cycleKey);
        if (!existing.isEmpty()) {
            return existing;
        }
        int targetCount = config.questCount(cycleType);
        List<QuestDefinition> picked = pickWeighted(pool.byCycle(cycleType), Set.of(), targetCount);
        List<PlayerQuest> toInsert = toPlayerQuests(playerUuid, cycleKey, cycleType, picked, now);
        return repository.insertQuests(toInsert);
    }

    public RerollOutcome reroll(
            UUID playerUuid,
            QuestCycleType cycleType,
            McQuestConfig config,
            QuestPoolConfig pool,
            Instant now
    ) {
        String cycleKey = cycleClock.cycleKey(cycleType, now);
        PlayerCycleState cycleState = repository.getOrCreateCycleState(playerUuid, cycleKey);
        int limit = config.rerollLimit(cycleType);
        if (cycleState.rerollsUsed() >= limit) {
            return new RerollOutcome(RerollStatus.NO_REROLLS_LEFT, 0, repository.findQuests(playerUuid, cycleKey));
        }

        List<PlayerQuest> current = repository.findQuests(playerUuid, cycleKey);
        int activeCount = 0;
        Set<String> allAssignedIds = new HashSet<>();
        Set<String> lockedIds = new HashSet<>();
        for (PlayerQuest q : current) {
            allAssignedIds.add(q.questId());
            if (q.status() == QuestStatus.ACTIVE) {
                activeCount++;
            } else {
                lockedIds.add(q.questId());
            }
        }
        if (activeCount == 0) {
            return new RerollOutcome(RerollStatus.NO_ACTIVE_QUESTS, limit - cycleState.rerollsUsed(), current);
        }

        List<QuestDefinition> poolForCycle = pool.byCycle(cycleType);
        List<QuestDefinition> replacement = pickWeighted(poolForCycle, allAssignedIds, activeCount);
        if (replacement.size() < activeCount) {
            // Fall back to allowing old ACTIVE quest IDs if pool size is small, still keeping locked IDs excluded
            replacement = pickWeighted(poolForCycle, lockedIds, activeCount);
        }
        if (replacement.isEmpty()) {
            return new RerollOutcome(RerollStatus.NO_ACTIVE_QUESTS, limit - cycleState.rerollsUsed(), current);
        }

        List<PlayerQuest> updated = repository.replaceActiveQuestsAndIncrementReroll(
                playerUuid,
                cycleKey,
                toPlayerQuests(playerUuid, cycleKey, cycleType, replacement, now)
        );
        int remaining = Math.max(0, limit - (cycleState.rerollsUsed() + 1));
        return new RerollOutcome(RerollStatus.SUCCESS, remaining, updated);
    }

    private List<QuestDefinition> pickWeighted(List<QuestDefinition> candidates, Set<String> excludedIds, int count) {
        List<QuestDefinition> available = new ArrayList<>();
        for (QuestDefinition def : candidates) {
            if (!excludedIds.contains(def.id())) {
                available.add(def);
            }
        }
        List<QuestDefinition> chosen = new ArrayList<>();
        while (!available.isEmpty() && chosen.size() < count) {
            int totalWeight = 0;
            for (QuestDefinition def : available) {
                totalWeight += def.weight();
            }
            int roll = random.nextInt(totalWeight);
            int acc = 0;
            int selectedIdx = 0;
            for (int i = 0; i < available.size(); i++) {
                acc += available.get(i).weight();
                if (roll < acc) {
                    selectedIdx = i;
                    break;
                }
            }
            chosen.add(available.remove(selectedIdx));
        }
        return chosen;
    }

    private List<PlayerQuest> toPlayerQuests(
            UUID playerUuid,
            String cycleKey,
            QuestCycleType cycleType,
            List<QuestDefinition> definitions,
            Instant now
    ) {
        List<PlayerQuest> list = new ArrayList<>(definitions.size());
        for (QuestDefinition def : definitions) {
            list.add(new PlayerQuest(
                    0L,
                    playerUuid,
                    cycleKey,
                    cycleType,
                    def.id(),
                    def.difficulty(),
                    def.objective().type(),
                    def.objective().target(),
                    def.objective().amount(),
                    0,
                    QuestStatus.ACTIVE,
                    null,
                    now,
                    null,
                    null
            ));
        }
        return list;
    }

    public enum RerollStatus {
        SUCCESS,
        NO_REROLLS_LEFT,
        NO_ACTIVE_QUESTS
    }

    public record RerollOutcome(RerollStatus status, int remainingRerolls, List<PlayerQuest> quests) {
    }
}
