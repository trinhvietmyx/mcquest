package com.ecoquest.bukkit.gui;

import com.ecoquest.model.QuestStatus;

/**
 * Filter modes for the OVERVIEW quest grid.
 */
public enum QuestFilterMode {
    ALL("Tất cả"),
    ACTIVE("Đang làm"),
    COMPLETED("Chờ nhận");

    private final String labelVi;

    QuestFilterMode(String labelVi) {
        this.labelVi = labelVi;
    }

    public String labelVi() {
        return labelVi;
    }

    public QuestFilterMode next() {
        return switch (this) {
            case ALL -> ACTIVE;
            case ACTIVE -> COMPLETED;
            case COMPLETED -> ALL;
        };
    }

    public boolean matches(QuestStatus status) {
        return switch (this) {
            case ALL -> true;
            case ACTIVE -> status == QuestStatus.ACTIVE;
            case COMPLETED -> status == QuestStatus.COMPLETED || status == QuestStatus.CLAIMING;
        };
    }
}
