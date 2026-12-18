package com.mcquest.model;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Item reward entry configured as legacy "MATERIAL:AMOUNT" or a rich mapping with name, lore, enchants, and CustomModelData.
 */
public record RewardItemSpec(
        String material,
        int amount,
        String displayName,
        List<String> lore,
        Map<String, Integer> enchantments,
        Integer customModelData
) {
    public RewardItemSpec {
        material = Objects.requireNonNull(material, "material").trim().toUpperCase(Locale.ROOT);
        if (material.isEmpty()) {
            throw new IllegalArgumentException("Reward item material cannot be blank");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Reward item amount must be > 0");
        }
        displayName = (displayName == null || displayName.isBlank()) ? null : displayName;
        lore = lore == null ? List.of() : List.copyOf(lore);
        if (enchantments == null || enchantments.isEmpty()) {
            enchantments = Map.of();
        } else {
            Map<String, Integer> normalized = new LinkedHashMap<>();
            for (Map.Entry<String, Integer> e : enchantments.entrySet()) {
                if (e.getKey() != null && !e.getKey().isBlank() && e.getValue() != null && e.getValue() > 0) {
                    normalized.put(e.getKey().trim().toLowerCase(Locale.ROOT), e.getValue());
                }
            }
            enchantments = Collections.unmodifiableMap(normalized);
        }
        if (customModelData != null && customModelData < 0) {
            throw new IllegalArgumentException("CustomModelData must be >= 0");
        }
    }

    public RewardItemSpec(String material, int amount) {
        this(material, amount, null, List.of(), Map.of(), null);
    }

    public boolean hasCustomMeta() {
        return displayName != null || !lore.isEmpty() || !enchantments.isEmpty() || customModelData != null;
    }
}
