package com.mcquest.model;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Persistent per-player HUD and audio preferences.
 */
public record PlayerPreferences(
        UUID playerUuid,
        boolean soundEnabled,
        boolean bossbarEnabled,
        Instant updatedAt
) {
    public PlayerPreferences {
        Objects.requireNonNull(playerUuid, "playerUuid");
        updatedAt = updatedAt == null ? Instant.now() : updatedAt;
    }

    public static PlayerPreferences defaults(UUID playerUuid, Instant now) {
        return new PlayerPreferences(playerUuid, true, true, now);
    }

    public PlayerPreferences withSoundEnabled(boolean enabled, Instant now) {
        return new PlayerPreferences(playerUuid, enabled, bossbarEnabled, now);
    }

    public PlayerPreferences withBossbarEnabled(boolean enabled, Instant now) {
        return new PlayerPreferences(playerUuid, soundEnabled, enabled, now);
    }
}
