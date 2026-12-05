package com.typemaster.model;

import java.time.LocalDateTime;

/**
 * Aggregated user performance statistics stored in the typing_statistics table.
 */
public class TypingStatistics {
    private long userId;
    private int totalTests;
    private double averageWpm;
    private double bestWpm;
    private double averageAccuracy;
    private double totalPracticeSeconds;
    private LocalDateTime lastTestAt;
    private LocalDateTime updatedAt;

    public TypingStatistics() {
    }

    public long getUserId() {
        return userId;
    }

    public void setUserId(long userId) {
        this.userId = userId;
    }

    public int getTotalTests() {
        return totalTests;
    }

    public void setTotalTests(int totalTests) {
        this.totalTests = totalTests;
    }

    public double getAverageWpm() {
        return averageWpm;
    }

    public void setAverageWpm(double averageWpm) {
        this.averageWpm = averageWpm;
    }

    public double getBestWpm() {
        return bestWpm;
    }

    public void setBestWpm(double bestWpm) {
        this.bestWpm = bestWpm;
    }

    public double getAverageAccuracy() {
        return averageAccuracy;
    }

    public void setAverageAccuracy(double averageAccuracy) {
        this.averageAccuracy = averageAccuracy;
    }

    public double getTotalPracticeSeconds() {
        return totalPracticeSeconds;
    }

    public void setTotalPracticeSeconds(double totalPracticeSeconds) {
        this.totalPracticeSeconds = totalPracticeSeconds;
    }

    public LocalDateTime getLastTestAt() {
        return lastTestAt;
    }

    public void setLastTestAt(LocalDateTime lastTestAt) {
        this.lastTestAt = lastTestAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
