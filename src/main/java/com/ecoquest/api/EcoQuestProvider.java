package com.ecoquest.api;

import java.util.Objects;

/**
 * Static entrypoint for accessing {@link EcoQuestAPI}.
 */
public final class EcoQuestProvider {
    private static volatile EcoQuestAPI instance;

    private EcoQuestProvider() {
    }

    public static EcoQuestAPI get() {
        EcoQuestAPI current = instance;
        if (current == null) {
            throw new IllegalStateException("EcoQuestAPI is not registered yet");
        }
        return current;
    }

    public static boolean isRegistered() {
        return instance != null;
    }

    public static void register(EcoQuestAPI api) {
        instance = Objects.requireNonNull(api, "api");
    }

    public static void unregister() {
        instance = null;
    }
}
