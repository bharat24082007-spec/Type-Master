package com.typemaster.service;

import com.typemaster.database.TestRepository;
import com.typemaster.model.TypingStatistics;
import com.typemaster.model.TypingTest;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/**
 * Coordinates persistence and retrieval of typing test results and aggregated user analytics.
 */
public class StatisticsService {

    private final TestRepository testRepository;

    public StatisticsService(TestRepository testRepository) {
        this.testRepository = testRepository;
    }

    public TypingTest saveCompletedTest(TypingTest test) throws SQLException {
        return testRepository.saveTest(test);
    }

    public TypingStatistics getUserStatistics(long userId) throws SQLException {
        return testRepository.findStatisticsByUserId(userId);
    }

    public List<TypingTest> getAllTestsForUser(long userId) throws SQLException {
        return testRepository.findByUserId(userId);
    }

    public List<TypingTest> getRecentTestsForUser(long userId, int limit) throws SQLException {
        return testRepository.findRecentByUserId(userId, limit);
    }

    public Optional<TypingTest> getTestById(long testId) throws SQLException {
        return testRepository.findById(testId);
    }

    public List<TestRepository.CategorySummary> getCategorySummaries(long userId) throws SQLException {
        return testRepository.findCategorySummaryByUserId(userId);
    }

    /**
     * Computes WPM delta between the latest 3 timed tests and the preceding 3 timed tests.
     */
    public double calculateRecentWpmTrend(List<TypingTest> testsNewestFirst) {
        List<TypingTest> timed = testsNewestFirst.stream()
                .filter(t -> !t.isPracticeMode())
                .toList();
        if (timed.size() < 4) {
            return 0.0;
        }
        int recentWindow = Math.min(3, timed.size() / 2);
        double recentAvg = timed.subList(0, recentWindow).stream()
                .mapToDouble(TypingTest::getGrossWpm)
                .average()
                .orElse(0.0);
        double olderAvg = timed.subList(recentWindow, recentWindow * 2).stream()
                .mapToDouble(TypingTest::getGrossWpm)
                .average()
                .orElse(0.0);
        return Math.round((recentAvg - olderAvg) * 100.0) / 100.0;
    }
}
