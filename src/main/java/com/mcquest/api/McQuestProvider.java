package com.mcquest.api;

import java.util.Objects;

/**
 * Static entrypoint for accessing {@link McQuestAPI}.
 */
public final class McQuestProvider {
    private static volatile McQuestAPI instance;

    private McQuestProvider() {
    }

    public static McQuestAPI get() {
        McQuestAPI current = instance;
        if (current == null) {
            throw new IllegalStateException("McQuestAPI is not registered yet");
        }
        return current;
    }

    public static boolean isRegistered() {
        return instance != null;
    }

    public static void register(McQuestAPI api) {
        instance = Objects.requireNonNull(api, "api");
    }

    public static void unregister() {
        instance = null;
    }
}
