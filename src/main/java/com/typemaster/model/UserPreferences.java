package com.typemaster.model;

import com.typemaster.config.AppConfig;

import java.time.LocalDateTime;

/**
 * Per-user UI and test preferences persisted in user_preferences.
 */
public class UserPreferences {
    private long userId;
    private String theme = AppConfig.THEME_DARK;
    private int defaultDuration = 60;
    private String defaultCategory = "Intermediate";
    private boolean soundEnabled = false;
    private LocalDateTime updatedAt;

    public UserPreferences() {
    }

    public UserPreferences(long userId) {
        this.userId = userId;
        this.updatedAt = LocalDateTime.now();
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public int getDefaultDuration() {
        return defaultDuration;
    }

    public void setDefaultDuration(int defaultDuration) {
        this.defaultDuration = defaultDuration;
    }

    public String getDefaultCategory() {
        return defaultCategory;
    }

    public void setDefaultCategory(String defaultCategory) {
        this.defaultCategory = defaultCategory;
    }

    public boolean isSoundEnabled() {
        return soundEnabled;
    }

    public void setSoundEnabled(boolean soundEnabled) {
        this.soundEnabled = soundEnabled;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
