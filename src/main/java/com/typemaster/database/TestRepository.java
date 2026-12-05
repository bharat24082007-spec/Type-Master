package com.typemaster.database;

import com.typemaster.model.TypingStatistics;
import com.typemaster.model.TypingTest;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * JDBC repository for typing test results and aggregated user statistics.
 */
public class TestRepository {

    public record CategorySummary(String category, int testCount, double averageWpm, double bestWpm, double averageAccuracy) {
    }

    public TypingTest saveTest(TypingTest test) throws SQLException {
        String insertSql = """
                INSERT INTO typing_tests (
                    user_id, passage_id, passage_category, passage_title,
                    duration_seconds, elapsed_seconds, gross_wpm, net_wpm,
                    accuracy, error_percentage, total_chars, correct_chars,
                    incorrect_chars, completion_percentage, performance_rating,
                    typed_text, completed_at, is_practice
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        LocalDateTime completedAt = test.getCompletedAt() != null ? test.getCompletedAt() : LocalDateTime.now();
        test.setCompletedAt(completedAt);

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setLong(1, test.getUserId());
                    ps.setLong(2, test.getPassageId());
                    ps.setString(3, test.getPassageCategory());
                    ps.setString(4, test.getPassageTitle());
                    ps.setInt(5, test.getDurationSeconds());
                    ps.setDouble(6, test.getElapsedSeconds());
                    ps.setDouble(7, test.getGrossWpm());
                    ps.setDouble(8, test.getNetWpm());
                    ps.setDouble(9, test.getAccuracy());
                    ps.setDouble(10, test.getErrorPercentage());
                    ps.setInt(11, test.getTotalChars());
                    ps.setInt(12, test.getCorrectChars());
                    ps.setInt(13, test.getIncorrectChars());
                    ps.setDouble(14, test.getCompletionPercentage());
                    ps.setString(15, test.getPerformanceRating());
                    ps.setString(16, test.getTypedText() == null ? "" : test.getTypedText());
                    ps.setString(17, completedAt.toString());
                    ps.setInt(18, test.isPracticeMode() ? 1 : 0);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (keys.next()) {
                            test.setId(keys.getLong(1));
                        }
                    }
                }

                recomputeUserStatistics(conn, test.getUserId());
                conn.commit();
                return test;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prevAutoCommit);
            }
        }
    }

    private void recomputeUserStatistics(Connection conn, long userId) throws SQLException {
        String timedAggSql = """
                SELECT
                    COUNT(*) AS total_tests,
                    COALESCE(AVG(gross_wpm), 0.0) AS avg_wpm,
                    COALESCE(MAX(gross_wpm), 0.0) AS best_wpm,
                    COALESCE(AVG(accuracy), 0.0) AS avg_acc,
                    MAX(completed_at) AS last_test_at
                FROM typing_tests
                WHERE user_id = ? AND is_practice = 0
                """;
        String totalTimeSql = """
                SELECT COALESCE(SUM(elapsed_seconds), 0.0) AS total_seconds
                FROM typing_tests
                WHERE user_id = ?
                """;

        int totalTests = 0;
        double avgWpm = 0.0;
        double bestWpm = 0.0;
        double avgAcc = 0.0;
        String lastTestAt = null;
        double totalSeconds = 0.0;

        try (PreparedStatement ps = conn.prepareStatement(timedAggSql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalTests = rs.getInt("total_tests");
                    avgWpm = rs.getDouble("avg_wpm");
                    bestWpm = rs.getDouble("best_wpm");
                    avgAcc = rs.getDouble("avg_acc");
                    lastTestAt = rs.getString("last_test_at");
                }
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(totalTimeSql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    totalSeconds = rs.getDouble("total_seconds");
                }
            }
        }

        String upsertSql = """
                INSERT INTO typing_statistics (
                    user_id, total_tests, average_wpm, best_wpm, average_accuracy,
                    total_practice_seconds, last_test_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(user_id) DO UPDATE SET
                    total_tests = excluded.total_tests,
                    average_wpm = excluded.average_wpm,
                    best_wpm = excluded.best_wpm,
                    average_accuracy = excluded.average_accuracy,
                    total_practice_seconds = excluded.total_practice_seconds,
                    last_test_at = excluded.last_test_at,
                    updated_at = excluded.updated_at
                """;

        try (PreparedStatement ps = conn.prepareStatement(upsertSql)) {
            ps.setLong(1, userId);
            ps.setInt(2, totalTests);
            ps.setDouble(3, avgWpm);
            ps.setDouble(4, bestWpm);
            ps.setDouble(5, avgAcc);
            ps.setDouble(6, totalSeconds);
            ps.setString(7, lastTestAt);
            ps.setString(8, LocalDateTime.now().toString());
            ps.executeUpdate();
        }
    }

    public TypingStatistics findStatisticsByUserId(long userId) throws SQLException {
        String sql = """
                SELECT user_id, total_tests, average_wpm, best_wpm, average_accuracy,
                       total_practice_seconds, last_test_at, updated_at
                FROM typing_statistics
                WHERE user_id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    TypingStatistics stats = new TypingStatistics();
                    stats.setUserId(rs.getLong("user_id"));
                    stats.setTotalTests(rs.getInt("total_tests"));
                    stats.setAverageWpm(rs.getDouble("average_wpm"));
                    stats.setBestWpm(rs.getDouble("best_wpm"));
                    stats.setAverageAccuracy(rs.getDouble("average_accuracy"));
                    stats.setTotalPracticeSeconds(rs.getDouble("total_practice_seconds"));
                    String lastTest = rs.getString("last_test_at");
                    if (lastTest != null && !lastTest.isBlank()) {
                        stats.setLastTestAt(LocalDateTime.parse(lastTest));
                    }
                    String updated = rs.getString("updated_at");
                    if (updated != null && !updated.isBlank()) {
                        stats.setUpdatedAt(LocalDateTime.parse(updated));
                    }
                    return stats;
                }
            }
        }
        TypingStatistics empty = new TypingStatistics();
        empty.setUserId(userId);
        empty.setUpdatedAt(LocalDateTime.now());
        return empty;
    }

    public List<TypingTest> findByUserId(long userId) throws SQLException {
        String sql = """
                SELECT t.*, p.content AS original_text
                FROM typing_tests t
                JOIN passages p ON t.passage_id = p.id
                WHERE t.user_id = ?
                ORDER BY t.completed_at DESC, t.id DESC
                """;
        List<TypingTest> tests = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tests.add(mapTypingTest(rs));
                }
            }
        }
        return tests;
    }

    public List<TypingTest> findRecentByUserId(long userId, int limit) throws SQLException {
        String sql = """
                SELECT t.*, p.content AS original_text
                FROM typing_tests t
                JOIN passages p ON t.passage_id = p.id
                WHERE t.user_id = ?
                ORDER BY t.completed_at DESC, t.id DESC
                LIMIT ?
                """;
        List<TypingTest> tests = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    tests.add(mapTypingTest(rs));
                }
            }
        }
        return tests;
    }

    public Optional<TypingTest> findById(long testId) throws SQLException {
        String sql = """
                SELECT t.*, p.content AS original_text
                FROM typing_tests t
                JOIN passages p ON t.passage_id = p.id
                WHERE t.id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, testId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapTypingTest(rs));
                }
                return Optional.empty();
            }
        }
    }

    public List<CategorySummary> findCategorySummaryByUserId(long userId) throws SQLException {
        String sql = """
                SELECT
                    passage_category,
                    COUNT(*) AS test_count,
                    AVG(gross_wpm) AS avg_wpm,
                    MAX(gross_wpm) AS best_wpm,
                    AVG(accuracy) AS avg_acc
                FROM typing_tests
                WHERE user_id = ? AND is_practice = 0
                GROUP BY passage_category
                ORDER BY avg_wpm DESC
                """;
        List<CategorySummary> list = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new CategorySummary(
                            rs.getString("passage_category"),
                            rs.getInt("test_count"),
                            rs.getDouble("avg_wpm"),
                            rs.getDouble("best_wpm"),
                            rs.getDouble("avg_acc")
                    ));
                }
            }
        }
        return list;
    }

    private TypingTest mapTypingTest(ResultSet rs) throws SQLException {
        TypingTest t = new TypingTest();
        t.setId(rs.getLong("id"));
        t.setUserId(rs.getLong("user_id"));
        t.setPassageId(rs.getLong("passage_id"));
        t.setPassageCategory(rs.getString("passage_category"));
        t.setPassageTitle(rs.getString("passage_title"));
        t.setDurationSeconds(rs.getInt("duration_seconds"));
        t.setElapsedSeconds(rs.getDouble("elapsed_seconds"));
        t.setGrossWpm(rs.getDouble("gross_wpm"));
        t.setNetWpm(rs.getDouble("net_wpm"));
        t.setAccuracy(rs.getDouble("accuracy"));
        t.setErrorPercentage(rs.getDouble("error_percentage"));
        t.setTotalChars(rs.getInt("total_chars"));
        t.setCorrectChars(rs.getInt("correct_chars"));
        t.setIncorrectChars(rs.getInt("incorrect_chars"));
        t.setCompletionPercentage(rs.getDouble("completion_percentage"));
        t.setPerformanceRating(rs.getString("performance_rating"));
        t.setTypedText(rs.getString("typed_text"));
        t.setOriginalText(rs.getString("original_text"));
        t.setCompletedAt(LocalDateTime.parse(rs.getString("completed_at")));
        t.setPracticeMode(rs.getInt("is_practice") == 1);
        return t;
    }
}
