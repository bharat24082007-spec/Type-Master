package com.typemaster.database;

import com.typemaster.model.Passage;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;

/**
 * JDBC repository for retrieving typing passages by category or ID.
 */
public class PassageRepository {

    public List<Passage> findAll() throws SQLException {
        String sql = "SELECT id, title, category, content, word_count, difficulty_level FROM passages ORDER BY category, id";
        List<Passage> result = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapPassage(rs));
            }
        }
        return result;
    }

    public List<Passage> findByCategory(String category) throws SQLException {
        String sql = """
                SELECT id, title, category, content, word_count, difficulty_level
                FROM passages
                WHERE category = ?
                ORDER BY id
                """;
        List<Passage> result = new ArrayList<>();
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, category);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapPassage(rs));
                }
            }
        }
        return result;
    }

    public List<Passage> findByCategoryAndLength(String category, String lengthFilter) throws SQLException {
        List<Passage> byCat = findByCategory(category);
        if (lengthFilter == null || "All".equalsIgnoreCase(lengthFilter)) {
            return byCat;
        }
        return byCat.stream()
                .filter(p -> lengthFilter.equalsIgnoreCase(p.getLengthLabel()))
                .toList();
    }

    public Optional<Passage> findById(long id) throws SQLException {
        String sql = """
                SELECT id, title, category, content, word_count, difficulty_level
                FROM passages
                WHERE id = ?
                """;
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapPassage(rs));
                }
                return Optional.empty();
            }
        }
    }

    public Optional<Passage> findRandomByCategory(String category, Long excludePassageId) throws SQLException {
        List<Passage> candidates = findByCategory(category);
        if (candidates.isEmpty()) {
            candidates = findAll();
        }
        if (candidates.isEmpty()) {
            return Optional.empty();
        }
        if (excludePassageId != null && candidates.size() > 1) {
            List<Passage> filtered = candidates.stream()
                    .filter(p -> p.getId() != excludePassageId)
                    .toList();
            if (!filtered.isEmpty()) {
                candidates = filtered;
            }
        }
        int idx = ThreadLocalRandom.current().nextInt(candidates.size());
        return Optional.of(candidates.get(idx));
    }

    private Passage mapPassage(ResultSet rs) throws SQLException {
        return new Passage(
                rs.getLong("id"),
                rs.getString("title"),
                rs.getString("category"),
                rs.getString("content"),
                rs.getInt("word_count"),
                rs.getInt("difficulty_level")
        );
    }
}
