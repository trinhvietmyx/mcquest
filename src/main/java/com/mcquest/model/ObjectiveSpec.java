package com.mcquest.model;

import com.mcquest.api.ObjectiveType;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;

/**
 * Objective specification supporting single targets, comma-separated target lists, and #TAG groups.
 */
public record ObjectiveSpec(
        ObjectiveType type,
        String customKey,
        String target,
        int amount
) {
    private static final Set<String> BUILTIN_CROPS = Set.of(
            "WHEAT", "CARROTS", "POTATOES", "BEETROOTS", "NETHER_WART",
            "COCOA", "SWEET_BERRY_BUSH", "TORCHFLOWER_CROP", "PITCHER_CROP"
    );
    private static final Set<String> BUILTIN_FISHES = Set.of(
            "COD", "SALMON", "TROPICAL_FISH", "PUFFERFISH"
    );

    public ObjectiveSpec {
        Objects.requireNonNull(type, "type");
        customKey = customKey == null ? "" : customKey.trim().toUpperCase(Locale.ROOT);
        target = Objects.requireNonNull(target, "target").trim().toUpperCase(Locale.ROOT);
        if (target.isEmpty()) {
            throw new IllegalArgumentException("Objective target cannot be empty");
        }
        if (amount <= 0) {
            throw new IllegalArgumentException("Objective amount must be > 0");
        }
    }

    public boolean matchesTarget(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            return false;
        }
        String normalized = candidate.trim().toUpperCase(Locale.ROOT);
        for (String rawToken : target.split(",")) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                continue;
            }
            if ("ANY".equals(token) || "*".equals(token)) {
                return true;
            }
            if (token.startsWith("#")) {
                if (matchesTag(token.substring(1), normalized)) {
                    return true;
                }
                continue;
            }
            if (token.equals(normalized)) {
                return true;
            }
            // Support deepslate ore variants when configured as base ore name
            if (type == ObjectiveType.BREAK_BLOCK && normalized.equals("DEEPSLATE_" + token)) {
                return true;
            }
        }
        return false;
    }

    private boolean matchesTag(String tagName, String candidate) {
        if (tagName.isEmpty()) {
            return false;
        }
        switch (tagName) {
            case "LOGS" -> {
                if (candidate.endsWith("_LOG") || candidate.endsWith("_STEM")
                        || candidate.endsWith("_HYPHAE") || candidate.endsWith("_WOOD")) {
                    return true;
                }
            }
            case "PLANKS" -> {
                if (candidate.endsWith("_PLANKS")) {
                    return true;
                }
            }
            case "ORES" -> {
                if (candidate.endsWith("_ORE") || "ANCIENT_DEBRIS".equals(candidate)) {
                    return true;
                }
            }
            case "WOOL" -> {
                if (candidate.endsWith("_WOOL")) {
                    return true;
                }
            }
            case "CROPS" -> {
                if (BUILTIN_CROPS.contains(candidate)) {
                    return true;
                }
            }
            case "FISHES" -> {
                if (BUILTIN_FISHES.contains(candidate)) {
                    return true;
                }
            }
            default -> {
            }
        }

        if (Bukkit.getServer() == null) {
            return false;
        }
        Material mat = Material.matchMaterial(candidate);
        if (mat == null) {
            return false;
        }
        NamespacedKey key = NamespacedKey.minecraft(tagName.toLowerCase(Locale.ROOT));
        Tag<Material> blockTag = Bukkit.getTag(Tag.REGISTRY_BLOCKS, key, Material.class);
        if (blockTag != null && blockTag.isTagged(mat)) {
            return true;
        }
        Tag<Material> itemTag = Bukkit.getTag(Tag.REGISTRY_ITEMS, key, Material.class);
        return itemTag != null && itemTag.isTagged(mat);
    }
}
