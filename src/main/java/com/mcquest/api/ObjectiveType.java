package com.mcquest.api;

/**
 * Supported objective categories for MCQuest tasks.
 */
public enum ObjectiveType {
    BREAK_BLOCK,
    PLACE_BLOCK,
    KILL_MOB,
    FISH_ITEM,
    CRAFT_ITEM,
    HARVEST_CROP,
    PLAYTIME_MINUTES,
    SMELT_ITEM,
    BREED_MOB,
    TAME_MOB,
    CUSTOM;

    /**
     * Parses an objective type name case-insensitively.
     *
     * @param raw configuration value
     * @return matching built-in ObjectiveType or CUSTOM when unknown
     */
    public static ObjectiveType fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Objective type cannot be blank");
        }
        String normalized = raw.trim().toUpperCase();
        for (ObjectiveType type : values()) {
            if (type.name().equals(normalized)) {
                return type;
            }
        }
        return CUSTOM;
    }
}
