package com.typemaster.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

/**
 * Central application configuration constants and runtime paths.
 */
public final class AppConfig {

    public static final String APP_NAME = "TypeMaster";
    public static final String APP_SUBTITLE = "Interactive Typing Speed Evaluation System";
    public static final String APP_VERSION = "1.0.0";

    public static final double WINDOW_MIN_WIDTH = 1140.0;
    public static final double WINDOW_MIN_HEIGHT = 740.0;
    public static final double WINDOW_DEFAULT_WIDTH = 1320.0;
    public static final double WINDOW_DEFAULT_HEIGHT = 840.0;

    public static final String THEME_DARK = "DARK";
    public static final String THEME_LIGHT = "LIGHT";

    public static final List<Integer> TEST_DURATIONS_SECONDS = List.of(30, 60, 120, 300);

    public static final List<String> PASSAGE_CATEGORIES = List.of(
            "Beginner",
            "Intermediate",
            "Advanced",
            "Programming",
            "General Knowledge"
    );

    public static final int MAX_PAUSES_PER_TEST = 3;

    private AppConfig() {
    }

    /**
     * Resolves the SQLite database file path. Can be overridden via system property
     * {@code typemaster.db.path} for testing or custom installations.
     */
    public static Path getDatabasePath() {
        String override = System.getProperty("typemaster.db.path");
        if (override != null && !override.isBlank()) {
            return Paths.get(override.trim());
        }
        String userHome = System.getProperty("user.home");
        return Paths.get(userHome, ".typemaster", "typemaster.db");
    }

    public static String formatDurationLabel(int seconds) {
        if (seconds < 60) {
            return seconds + " sec";
        }
        int minutes = seconds / 60;
        int rem = seconds % 60;
        if (rem == 0) {
            return minutes + (minutes == 1 ? " min" : " mins");
        }
        return String.format("%d:%02d", minutes, rem);
    }

    public static String formatClock(double seconds) {
        int total = Math.max(0, (int) Math.ceil(seconds));
        int mins = total / 60;
        int secs = total % 60;
        return String.format("%02d:%02d", mins, secs);
    }

    public static String formatPracticeTime(double totalSeconds) {
        int total = Math.max(0, (int) Math.round(totalSeconds));
        int hours = total / 3600;
        int mins = (total % 3600) / 60;
        int secs = total % 60;
        if (hours > 0) {
            return String.format("%dh %dm", hours, mins);
        }
        if (mins > 0) {
            return String.format("%dm %ds", mins, secs);
        }
        return secs + "s";
    }
}
