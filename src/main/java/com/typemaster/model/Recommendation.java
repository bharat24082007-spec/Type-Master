package com.typemaster.model;

/**
 * Rule-based improvement recommendation derived from user performance data.
 */
public class Recommendation {
    public enum Level {
        INFO,
        FOCUS,
        SUCCESS,
        WARNING
    }

    private final String title;
    private final String description;
    private final String actionLabel;
    private final Level level;

    public Recommendation(String title, String description, String actionLabel, Level level) {
        this.title = title;
        this.description = description;
        this.actionLabel = actionLabel;
        this.level = level;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public String getActionLabel() {
        return actionLabel;
    }

    public Level getLevel() {
        return level;
    }
}
