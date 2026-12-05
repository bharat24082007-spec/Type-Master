package com.typemaster.model;

import java.util.Collections;
import java.util.Map;

/**
 * Immutable snapshot of calculated typing metrics for live feedback or final results.
 */
public class TypingResult {
    private final double wpm;
    private final double netWpm;
    private final double accuracy;
    private final double errorPercentage;
    private final int totalCharsTyped;
    private final int correctChars;
    private final int incorrectChars;
    private final int passageLength;
    private final double completionPercentage;
    private final double elapsedSeconds;
    private final int configuredDurationSeconds;
    private final String performanceRating;
    private final Map<Character, Integer> mistypedCharCounts;

    public TypingResult(
            double wpm,
            double netWpm,
            double accuracy,
            double errorPercentage,
            int totalCharsTyped,
            int correctChars,
            int incorrectChars,
            int passageLength,
            double completionPercentage,
            double elapsedSeconds,
            int configuredDurationSeconds,
            String performanceRating,
            Map<Character, Integer> mistypedCharCounts) {
        this.wpm = wpm;
        this.netWpm = netWpm;
        this.accuracy = accuracy;
        this.errorPercentage = errorPercentage;
        this.totalCharsTyped = totalCharsTyped;
        this.correctChars = correctChars;
        this.incorrectChars = incorrectChars;
        this.passageLength = passageLength;
        this.completionPercentage = completionPercentage;
        this.elapsedSeconds = elapsedSeconds;
        this.configuredDurationSeconds = configuredDurationSeconds;
        this.performanceRating = performanceRating;
        this.mistypedCharCounts = mistypedCharCounts == null
                ? Collections.emptyMap()
                : Collections.unmodifiableMap(mistypedCharCounts);
    }

    public double getWpm() {
        return wpm;
    }

    public double getNetWpm() {
        return netWpm;
    }

    public double getAccuracy() {
        return accuracy;
    }

    public double getErrorPercentage() {
        return errorPercentage;
    }

    public int getTotalCharsTyped() {
        return totalCharsTyped;
    }

    public int getCorrectChars() {
        return correctChars;
    }

    public int getIncorrectChars() {
        return incorrectChars;
    }

    public int getPassageLength() {
        return passageLength;
    }

    public double getCompletionPercentage() {
        return completionPercentage;
    }

    public double getElapsedSeconds() {
        return elapsedSeconds;
    }

    public int getConfiguredDurationSeconds() {
        return configuredDurationSeconds;
    }

    public String getPerformanceRating() {
        return performanceRating;
    }

    public Map<Character, Integer> getMistypedCharCounts() {
        return mistypedCharCounts;
    }
}
