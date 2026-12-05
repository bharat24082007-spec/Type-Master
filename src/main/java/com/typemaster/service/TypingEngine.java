package com.typemaster.service;

import com.typemaster.model.Passage;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Pure performance calculation engine for real-time and final typing evaluation.
 * Completely independent of JavaFX UI components.
 */
public class TypingEngine {

    /**
     * Evaluates the user's typed text against the original passage.
     *
     * @param originalPassage           the target passage text
     * @param typedText                 the user's typed text
     * @param elapsedSeconds            active elapsed typing duration in seconds
     * @param configuredDurationSeconds configured test duration in seconds (0 for untimed practice)
     * @return immutable {@link TypingResult} containing all calculated metrics
     */
    public TypingResult evaluate(
            String originalPassage,
            String typedText,
            double elapsedSeconds,
            int configuredDurationSeconds) {

        String target = originalPassage == null ? "" : originalPassage;
        String input = typedText == null ? "" : typedText;

        int passageLength = target.length();
        int effectiveLength = Math.min(input.length(), passageLength);

        int correctChars = 0;
        int incorrectChars = 0;
        Map<Character, Integer> mistypedChars = new LinkedHashMap<>();

        for (int i = 0; i < effectiveLength; i++) {
            char expected = target.charAt(i);
            char actual = input.charAt(i);
            if (actual == expected) {
                correctChars++;
            } else {
                incorrectChars++;
                mistypedChars.merge(expected, 1, Integer::sum);
            }
        }

        int totalCharsTyped = effectiveLength;
        double safeElapsed = Math.max(0.0, elapsedSeconds);
        double timeInMinutes = safeElapsed / 60.0;

        // Standard WPM = (Correct characters / 5) / Time in minutes
        double wpm = (timeInMinutes > 0.0 && correctChars > 0)
                ? (correctChars / 5.0) / timeInMinutes
                : 0.0;

        // Net WPM penalizes uncorrected errors: max(0, ((Total / 5) - Incorrect) / Time in minutes)
        double netWpm = (timeInMinutes > 0.0 && totalCharsTyped > 0)
                ? Math.max(0.0, ((totalCharsTyped / 5.0) - incorrectChars) / timeInMinutes)
                : 0.0;

        double accuracy = totalCharsTyped > 0
                ? (correctChars * 100.0) / totalCharsTyped
                : 0.0;

        double errorPercentage = totalCharsTyped > 0
                ? (incorrectChars * 100.0) / totalCharsTyped
                : 0.0;

        double completionPercentage = passageLength > 0
                ? Math.min(100.0, (totalCharsTyped * 100.0) / passageLength)
                : 0.0;

        String rating = determinePerformanceRating(wpm, accuracy, totalCharsTyped);

        return new TypingResult(
                roundTwo(wpm),
                roundTwo(netWpm),
                roundTwo(accuracy),
                roundTwo(errorPercentage),
                totalCharsTyped,
                correctChars,
                incorrectChars,
                passageLength,
                roundTwo(completionPercentage),
                roundTwo(safeElapsed),
                configuredDurationSeconds,
                rating,
                mistypedChars
        );
    }

    public String determinePerformanceRating(double wpm, double accuracy, int totalCharsTyped) {
        if (totalCharsTyped <= 0) {
            return "Incomplete";
        }
        if (wpm >= 80.0 && accuracy >= 96.0) {
            return "Elite";
        }
        if (wpm >= 65.0 && accuracy >= 94.0) {
            return "Excellent";
        }
        if (wpm >= 45.0 && accuracy >= 90.0) {
            return "Proficient";
        }
        if (wpm >= 25.0 && accuracy >= 82.0) {
            return "Developing";
        }
        return "Beginner";
    }

    public TypingTest buildTypingTest(
            User user,
            Passage passage,
            String typedText,
            TypingResult result,
            boolean practiceMode) {
        TypingTest test = new TypingTest();
        test.setUserId(user.getId());
        test.setPassageId(passage.getId());
        test.setPassageCategory(passage.getCategory());
        test.setPassageTitle(passage.getTitle());
        test.setDurationSeconds(result.getConfiguredDurationSeconds());
        test.setElapsedSeconds(result.getElapsedSeconds());
        test.setGrossWpm(result.getWpm());
        test.setNetWpm(result.getNetWpm());
        test.setAccuracy(result.getAccuracy());
        test.setErrorPercentage(result.getErrorPercentage());
        test.setTotalChars(result.getTotalCharsTyped());
        test.setCorrectChars(result.getCorrectChars());
        test.setIncorrectChars(result.getIncorrectChars());
        test.setCompletionPercentage(result.getCompletionPercentage());
        test.setPerformanceRating(result.getPerformanceRating());
        test.setTypedText(typedText == null ? "" : typedText);
        test.setOriginalText(passage.getContent());
        test.setCompletedAt(LocalDateTime.now());
        test.setPracticeMode(practiceMode);
        return test;
    }

    private static double roundTwo(double value) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return 0.0;
        }
        return Math.round(value * 100.0) / 100.0;
    }
}
