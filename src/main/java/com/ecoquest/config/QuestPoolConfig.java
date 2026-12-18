package com.ecoquest.config;

import com.ecoquest.model.QuestCycleType;
import com.ecoquest.model.QuestDefinition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Validated quest catalog loaded from quests.yml.
 */
public final class QuestPoolConfig {
    private final Map<String, QuestDefinition> definitions;

    public QuestPoolConfig(Map<String, QuestDefinition> definitions) {
        this.definitions = Collections.unmodifiableMap(new LinkedHashMap<>(definitions));
    }

    public Map<String, QuestDefinition> all() {
        return definitions;
    }

    public Optional<QuestDefinition> findById(String questId) {
        if (questId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(definitions.get(questId));
    }

    public List<QuestDefinition> byCycle(QuestCycleType cycle) {
        List<QuestDefinition> list = new ArrayList<>();
        for (QuestDefinition def : definitions.values()) {
            if (def.cycle() == cycle) {
                list.add(def);
            }
        }
        return Collections.unmodifiableList(list);
    }

    public int size() {
        return definitions.size();
    }
}
