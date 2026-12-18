package com.mcquest.bukkit.gui;

import com.mcquest.model.QuestStatus;

/**
 * Filter modes for the OVERVIEW quest grid.
 */
public enum QuestFilterMode {
    ALL("Tất cả", "All"),
    ACTIVE("Đang làm", "Active"),
    COMPLETED("Chờ nhận", "Ready");

    private final String labelVi;
    private final String labelEn;

    QuestFilterMode(String labelVi, String labelEn) {
        this.labelVi = labelVi;
        this.labelEn = labelEn;
    }

    public String labelVi() {
        return labelVi;
    }

    public String labelEn() {
        return labelEn;
    }

    public String label(String language) {
        return "en".equalsIgnoreCase(language) ? labelEn : labelVi;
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
