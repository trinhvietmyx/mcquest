package com.mcquest.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Tracks recent player movement and interactions to prevent AFK farming on PLAYTIME_MINUTES quests.
 */
public final class AfkActivityTracker {
    private static final float MIN_LOOK_DELTA_DEGREES = 5.0f;

    private final Map<UUID, ActivityState> states = new ConcurrentHashMap<>();

    public void recordActivity(UUID playerUuid, Instant now) {
        if (playerUuid == null || now == null) {
            return;
        }
        states.compute(playerUuid, (id, prev) -> {
            if (prev == null) {
                return new ActivityState("", 0, 0, 0, 0f, 0f, now);
            }
            return new ActivityState(prev.world(), prev.blockX(), prev.blockY(), prev.blockZ(), prev.yaw(), prev.pitch(), now);
        });
    }

    public void recordMovement(
            UUID playerUuid,
            String world,
            int blockX,
            int blockY,
            int blockZ,
            float yaw,
            float pitch,
            Instant now
    ) {
        if (playerUuid == null || now == null) {
            return;
        }
        states.compute(playerUuid, (id, prev) -> {
            if (prev == null) {
                return new ActivityState(world, blockX, blockY, blockZ, yaw, pitch, now);
            }
            boolean movedBlock = !prev.world().equals(world)
                    || prev.blockX() != blockX
                    || prev.blockY() != blockY
                    || prev.blockZ() != blockZ;
            boolean rotatedLook = Math.abs(yaw - prev.yaw()) >= MIN_LOOK_DELTA_DEGREES
                    || Math.abs(pitch - prev.pitch()) >= MIN_LOOK_DELTA_DEGREES;
            if (movedBlock || rotatedLook) {
                return new ActivityState(world, blockX, blockY, blockZ, yaw, pitch, now);
            }
            return prev;
        });
    }

    public boolean isAfk(UUID playerUuid, int afkTimeoutSeconds, Instant now) {
        if (playerUuid == null || now == null || afkTimeoutSeconds <= 0) {
            return false;
        }
        ActivityState state = states.get(playerUuid);
        if (state == null) {
            return false;
        }
        return Duration.between(state.lastActiveAt(), now).getSeconds() >= afkTimeoutSeconds;
    }

    public void remove(UUID playerUuid) {
        if (playerUuid != null) {
            states.remove(playerUuid);
        }
    }

    public void clear() {
        states.clear();
    }

    public record ActivityState(
            String world,
            int blockX,
            int blockY,
            int blockZ,
            float yaw,
            float pitch,
            Instant lastActiveAt
    ) {
    }
}
