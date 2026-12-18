package com.ecoquest.model;

import java.util.Objects;

/**
 * Immutable quest template loaded from quests.yml.
 */
public record QuestDefinition(
        String id,
        String name,
        String description,
        QuestCycleType cycle,
        QuestDifficulty difficulty,
        int weight,
        ObjectiveSpec objective,
        RewardSpec reward
) {
    public QuestDefinition {
        id = Objects.requireNonNull(id, "id").trim();
        if (id.isEmpty()) {
            throw new IllegalArgumentException("Quest id cannot be blank");
        }
        name = Objects.requireNonNull(name, "name").trim();
        description = description == null ? "" : description.trim();
        Objects.requireNonNull(cycle, "cycle");
        Objects.requireNonNull(difficulty, "difficulty");
        if (weight <= 0) {
            throw new IllegalArgumentException("Quest weight must be > 0");
        }
        Objects.requireNonNull(objective, "objective");
        Objects.requireNonNull(reward, "reward");
    }
}
