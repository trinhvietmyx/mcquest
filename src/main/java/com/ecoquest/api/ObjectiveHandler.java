package com.ecoquest.api;

import com.ecoquest.model.ObjectiveSpec;

/**
 * Service Provider Interface (SPI) for plugins extending EcoQuest with custom objective types.
 */
public interface ObjectiveHandler {

    /**
     * @return unique uppercase custom objective key (e.g. "MYTHIC_KILL")
     */
    String customKey();

    /**
     * Evaluates whether an incoming custom trigger matches the configured objective spec.
     *
     * @param spec configured objective specification
     * @param targetKey normalized event target key
     * @return true if progress should be recorded
     */
    boolean matches(ObjectiveSpec spec, String targetKey);
}
