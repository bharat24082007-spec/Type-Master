package com.typemaster.database;

import com.typemaster.config.AppConfig;
import com.typemaster.model.User;
import com.typemaster.model.UserPreferences;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * JDBC repository for user accounts and user preferences.
 */
public class UserRepository {

    public User createUser(String username, String displayName, String passwordHash) throws SQLException {
        LocalDateTime now = LocalDateTime.now();
        String nowIso = now.toString();

        String insertUserSql = """
                INSERT INTO users (username, display_name, password_hash, created_at)
                VALUES (?, ?, ?, ?)
                """;
        String insertStatsSql = """
                INSERT INTO typing_statistics
                (user_id, total_tests, average_wpm, best_wpm, average_accuracy, total_practice_seconds, last_test_at, updated_at)
                VALUES (?, 0, 0.0, 0.0, 0.0, 0.0, NULL, ?)
                """;
        String insertPrefsSql = """
                INSERT INTO user_preferences
                (user_id, theme, default_duration, default_category, sound_enabled, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean prevAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);
            try {
                long userId;
                try (PreparedStatement ps = conn.prepareStatement(insertUserSql, Statement.RETURN_GENERATED_KEYS)) {
                    ps.setString(1, username.trim());
                    ps.setString(2, displayName.trim());
                    ps.setString(3, passwordHash);
                    ps.setString(4, nowIso);
                    ps.executeUpdate();
                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException("Creating user failed, no ID obtained.");
                        }
                        userId = keys.getLong(1);
                    }
                }

                try (PreparedStatement ps = conn.prepareStatement(insertStatsSql)) {
                    ps.setLong(1, userId);
                    ps.setString(2, nowIso);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = conn.prepareStatement(insertPrefsSql)) {
                    ps.setLong(1, userId);
                    ps.setString(2, AppConfig.THEME_DARK);
                    ps.setInt(3, 60);
                    ps.setString(4, "Intermediate");
                    ps.setInt(5, 0);
                    ps.setString(6, nowIso);
                    ps.executeUpdate();
                }

                conn.commit();
                return new User(userId, username.trim(), displayName.trim(), passwordHash, now);
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            } finally {
                conn.setAutoCommit(prevAutoCommit);
            }
        }
    }

    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = """
                SELECT id, username, display_name, password_hash, created_at
                FROM users
                WHERE username = ? COLLATE NOCASE
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<User> findById(long userId) throws SQLException {
        String sql = """
                SELECT id, username, display_name, password_hash, created_at
                FROM users
                WHERE id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapUser(rs));
                }
                return Optional.empty();
            }
        }
    }

    public boolean existsByUsername(String username) throws SQLException {
        String sql = "SELECT 1 FROM users WHERE username = ? COLLATE NOCASE LIMIT 1";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, username.trim());
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public void updateDisplayName(long userId, String displayName) throws SQLException {
        String sql = "UPDATE users SET display_name = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, displayName.trim());
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public void updatePasswordHash(long userId, String passwordHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, passwordHash);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    public UserPreferences findPreferencesByUserId(long userId) throws SQLException {
        String sql = """
                SELECT user_id, theme, default_duration, default_category, sound_enabled, updated_at
                FROM user_preferences
                WHERE user_id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    UserPreferences prefs = new UserPreferences(rs.getLong("user_id"));
                    prefs.setTheme(rs.getString("theme"));
                    prefs.setDefaultDuration(rs.getInt("default_duration"));
                    prefs.setDefaultCategory(rs.getString("default_category"));
                    prefs.setSoundEnabled(rs.getInt("sound_enabled") == 1);
                    String updated = rs.getString("updated_at");
                    if (updated != null && !updated.isBlank()) {
                        prefs.setUpdatedAt(LocalDateTime.parse(updated));
                    }
                    return prefs;
                }
            }
        }
        UserPreferences fallback = new UserPreferences(userId);
        savePreferences(fallback);
        return fallback;
    }

    public void savePreferences(UserPreferences prefs) throws SQLException {
        String nowIso = LocalDateTime.now().toString();
        String sql = """
                INSERT INTO user_preferences (user_id, theme, default_duration, default_category, sound_enabled, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(user_id) DO UPDATE SET
                    theme = excluded.theme,
                    default_duration = excluded.default_duration,
                    default_category = excluded.default_category,
                    sound_enabled = excluded.sound_enabled,
                    updated_at = excluded.updated_at
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, prefs.getUserId());
            ps.setString(2, prefs.getTheme());
            ps.setInt(3, prefs.getDefaultDuration());
            ps.setString(4, prefs.getDefaultCategory());
            ps.setInt(5, prefs.isSoundEnabled() ? 1 : 0);
            ps.setString(6, nowIso);
            ps.executeUpdate();
        }
    }

    private User mapUser(ResultSet rs) throws SQLException {
        return new User(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("display_name"),
                rs.getString("password_hash"),
                LocalDateTime.parse(rs.getString("created_at"))
        );
    }
}
