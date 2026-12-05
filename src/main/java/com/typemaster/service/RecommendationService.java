package com.typemaster.service;

import com.typemaster.model.Recommendation;
import com.typemaster.model.Recommendation.Level;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingStatistics;
import com.typemaster.model.TypingTest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Generates rule-based, transparent typing skill recommendations from actual test metrics.
 */
public class RecommendationService {

    /**
     * Produces recommendations for a single completed test or practice session.
     */
    public List<Recommendation> generateForTest(TypingTest test, TypingResult liveResult) {
        List<Recommendation> recommendations = new ArrayList<>();
        if (test == null) {
            return recommendations;
        }

        double accuracy = test.getAccuracy();
        double wpm = test.getGrossWpm();
        double errorRate = test.getErrorPercentage();

        if (test.getTotalChars() == 0) {
            recommendations.add(new Recommendation(
                    "Complete a Full Attempt",
                    "No characters were recorded in this session. Start typing when ready to receive tailored metrics.",
                    "Retake Test",
                    Level.INFO
            ));
            return recommendations;
        }

        if (accuracy < 88.0 || errorRate > 12.0) {
            recommendations.add(new Recommendation(
                    "Prioritize Accuracy Before Speed",
                    String.format("Your error rate reached %.1f%%. Slow your pace by 15-20%% and aim for clean keystrokes until accuracy stays above 93%%.", errorRate),
                    "Practice Slowly",
                    Level.WARNING
            ));
        } else if (accuracy < 94.0) {
            recommendations.add(new Recommendation(
                    "Tighten Keystroke Precision",
                    String.format("Accuracy is %.1f%%. Pausing briefly before punctuation and tricky letter pairs will lift your net speed.", accuracy),
                    "Refine Accuracy",
                    Level.FOCUS
            ));
        }

        if (wpm < 35.0 && accuracy >= 90.0) {
            recommendations.add(new Recommendation(
                    "Build Rhythm on Frequent Words",
                    String.format("Your accuracy is solid (%.1f%%), while speed is %.1f WPM. Practice Beginner or Intermediate passages daily to build muscle memory.", accuracy, wpm),
                    "Practice Rhythm",
                    Level.FOCUS
            ));
        } else if (wpm >= 60.0 && accuracy >= 95.0) {
            recommendations.add(new Recommendation(
                    "Ready for Higher Complexity",
                    String.format("Strong %.1f WPM at %.1f%% accuracy! Challenge yourself with Advanced or Programming passages and 2-5 minute durations.", wpm, accuracy),
                    "Try Advanced",
                    Level.SUCCESS
            ));
        }

        if (test.getCompletionPercentage() < 35.0 && test.getElapsedSeconds() >= 25.0) {
            recommendations.add(new Recommendation(
                    "Maintain Steady Endurance",
                    "Try keeping your eyes two words ahead of your cursor to reduce hesitation between phrases.",
                    "Keep Flowing",
                    Level.INFO
            ));
        }

        if (liveResult != null && !liveResult.getMistypedCharCounts().isEmpty()) {
            String topTargets = liveResult.getMistypedCharCounts().entrySet().stream()
                    .sorted(Map.Entry.<Character, Integer>comparingByValue(Comparator.reverseOrder()))
                    .limit(3)
                    .map(e -> formatExpectedChar(e.getKey()) + " (" + e.getValue() + "x)")
                    .reduce((a, b) -> a + ", " + b)
                    .orElse("");
            if (!topTargets.isEmpty()) {
                recommendations.add(new Recommendation(
                        "Watch Most-Missed Characters",
                        "Most frequent target misses in this session: " + topTargets + ". Focus on clean finger reach for these keys.",
                        "Target Weak Keys",
                        Level.INFO
                ));
            }
        }

        if (recommendations.isEmpty()) {
            recommendations.add(new Recommendation(
                    "Balanced Speed and Control",
                    String.format("Solid run at %.1f WPM with %.1f%% accuracy. Keep alternating between standard prose and technical passages.", wpm, accuracy),
                    "Stay Consistent",
                    Level.SUCCESS
            ));
        }

        return recommendations;
    }

    /**
     * Produces overarching recommendations for the dashboard based on user history.
     */
    public List<Recommendation> generateForProfile(
            TypingStatistics stats,
            List<TypingTest> recentTests,
            double wpmTrendDelta) {
        List<Recommendation> recommendations = new ArrayList<>();

        if (stats == null || stats.getTotalTests() == 0) {
            recommendations.add(new Recommendation(
                    "Establish Your Baseline",
                    "Complete a 60-second Intermediate test so TypeMaster can benchmark your WPM, accuracy, and improvement trends.",
                    "Start First Test",
                    Level.INFO
            ));
            recommendations.add(new Recommendation(
                    "Warm Up in Practice Mode",
                    "Use Practice Mode with Beginner passages to get comfortable with the real-time character feedback.",
                    "Open Practice",
                    Level.FOCUS
            ));
            return recommendations;
        }

        double avgAcc = stats.getAverageAccuracy();
        double avgWpm = stats.getAverageWpm();

        if (avgAcc < 90.0) {
            recommendations.add(new Recommendation(
                    "Focus on Accuracy First",
                    String.format("Your overall average accuracy is %.1f%%. Deliberate, slower runs above 94%% accuracy will raise your net WPM faster than rushing.", avgAcc),
                    "Accuracy Drill",
                    Level.WARNING
            ));
        }

        if (avgWpm < 40.0) {
            recommendations.add(new Recommendation(
                    "Practice Frequently Used Words",
                    String.format("Your average speed is %.1f WPM. Short 30s and 60s sessions on Beginner and Intermediate passages build smooth word-level bursts.", avgWpm),
                    "Speed Drill",
                    Level.FOCUS
            ));
        }

        if (wpmTrendDelta >= 3.0 && avgAcc >= 92.0) {
            recommendations.add(new Recommendation(
                    "Consistent Upward Momentum",
                    String.format("Your recent tests improved by +%.1f WPM while holding %.1f%% accuracy. Step up to Advanced or Programming passages.", wpmTrendDelta, avgAcc),
                    "Level Up",
                    Level.SUCCESS
            ));
        } else if (wpmTrendDelta <= -3.0) {
            recommendations.add(new Recommendation(
                    "Reset Your Rhythm",
                    String.format("Recent speed dipped by %.1f WPM. Take a relaxed 60-second Practice session focusing on posture and steady cadence.", Math.abs(wpmTrendDelta)),
                    "Relaxed Practice",
                    Level.INFO
            ));
        }

        boolean hasProgramming = recentTests != null && recentTests.stream()
                .anyMatch(t -> "Programming".equalsIgnoreCase(t.getPassageCategory()));
        if (!hasProgramming && stats.getTotalTests() >= 3) {
            recommendations.add(new Recommendation(
                    "Try Programming Syntax Passages",
                    "You have not tested Programming passages recently. Practicing braces, semicolons, and camelCase sharpens coding fluency.",
                    "Try Programming",
                    Level.INFO
            ));
        }

        if (recommendations.isEmpty()) {
            recommendations.add(new Recommendation(
                    "Steady Performance Trajectory",
                    String.format("Averaging %.1f WPM at %.1f%% accuracy across %d completed tests. Try a 2-minute or 5-minute endurance test next.",
                            avgWpm, avgAcc, stats.getTotalTests()),
                    "Endurance Test",
                    Level.SUCCESS
            ));
        }

        return recommendations;
    }

    private String formatExpectedChar(char c) {
        if (c == ' ') {
            return "[Space]";
        }
        if (c == '\n') {
            return "[Enter]";
        }
        return "'" + c + "'";
    }
}
