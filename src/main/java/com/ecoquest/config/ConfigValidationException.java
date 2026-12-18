package com.ecoquest.config;

import java.util.Collections;
import java.util.List;

/**
 * Thrown when config.yml or quests.yml contains invalid keys or YAML syntax errors.
 */
public final class ConfigValidationException extends RuntimeException {
    private final List<String> errors;

    public ConfigValidationException(List<String> errors) {
        super(String.join("; ", errors));
        this.errors = Collections.unmodifiableList(errors);
    }

    public List<String> errors() {
        return errors;
    }
}
