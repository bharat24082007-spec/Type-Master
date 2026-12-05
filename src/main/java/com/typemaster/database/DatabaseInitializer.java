package com.typemaster.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Initializes the SQLite database schema and seeds default typing passages.
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            createTables(conn);
            seedPassagesIfEmpty(conn);
        }
    }

    private static void createTables(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS users (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        username TEXT NOT NULL UNIQUE COLLATE NOCASE,
                        display_name TEXT NOT NULL,
                        password_hash TEXT NOT NULL,
                        created_at TEXT NOT NULL
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS passages (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        content TEXT NOT NULL,
                        word_count INTEGER NOT NULL,
                        difficulty_level INTEGER NOT NULL DEFAULT 1
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS typing_tests (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        user_id INTEGER NOT NULL,
                        passage_id INTEGER NOT NULL,
                        passage_category TEXT NOT NULL,
                        passage_title TEXT NOT NULL,
                        duration_seconds INTEGER NOT NULL,
                        elapsed_seconds REAL NOT NULL,
                        gross_wpm REAL NOT NULL,
                        net_wpm REAL NOT NULL,
                        accuracy REAL NOT NULL,
                        error_percentage REAL NOT NULL,
                        total_chars INTEGER NOT NULL,
                        correct_chars INTEGER NOT NULL,
                        incorrect_chars INTEGER NOT NULL,
                        completion_percentage REAL NOT NULL,
                        performance_rating TEXT NOT NULL,
                        typed_text TEXT NOT NULL,
                        completed_at TEXT NOT NULL,
                        is_practice INTEGER NOT NULL DEFAULT 0,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
                        FOREIGN KEY (passage_id) REFERENCES passages(id) ON DELETE RESTRICT
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS typing_statistics (
                        user_id INTEGER PRIMARY KEY,
                        total_tests INTEGER NOT NULL DEFAULT 0,
                        average_wpm REAL NOT NULL DEFAULT 0.0,
                        best_wpm REAL NOT NULL DEFAULT 0.0,
                        average_accuracy REAL NOT NULL DEFAULT 0.0,
                        total_practice_seconds REAL NOT NULL DEFAULT 0.0,
                        last_test_at TEXT,
                        updated_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                    );
                    """);

            stmt.execute("""
                    CREATE TABLE IF NOT EXISTS user_preferences (
                        user_id INTEGER PRIMARY KEY,
                        theme TEXT NOT NULL DEFAULT 'DARK',
                        default_duration INTEGER NOT NULL DEFAULT 60,
                        default_category TEXT NOT NULL DEFAULT 'Intermediate',
                        sound_enabled INTEGER NOT NULL DEFAULT 0,
                        updated_at TEXT NOT NULL,
                        FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
                    );
                    """);

            stmt.execute("""
                    CREATE INDEX IF NOT EXISTS idx_typing_tests_user_completed
                    ON typing_tests(user_id, completed_at DESC);
                    """);

            stmt.execute("""
                    CREATE INDEX IF NOT EXISTS idx_passages_category
                    ON passages(category);
                    """);
        }
    }

    private static void seedPassagesIfEmpty(Connection conn) throws SQLException {
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT COUNT(*) FROM passages")) {
            if (rs.next() && rs.getInt(1) > 0) {
                return;
            }
        }

        List<SeedPassage> seeds = buildDefaultPassages();
        String sql = """
                INSERT INTO passages (title, category, content, word_count, difficulty_level)
                VALUES (?, ?, ?, ?, ?)
                """;
        boolean previousAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (SeedPassage seed : seeds) {
                int words = seed.content().trim().split("\\s+").length;
                ps.setString(1, seed.title());
                ps.setString(2, seed.category());
                ps.setString(3, seed.content());
                ps.setInt(4, words);
                ps.setInt(5, seed.difficulty());
                ps.addBatch();
            }
            ps.executeBatch();
            conn.commit();
        } catch (SQLException ex) {
            conn.rollback();
            throw ex;
        } finally {
            conn.setAutoCommit(previousAutoCommit);
        }
    }

    private static List<SeedPassage> buildDefaultPassages() {
        return List.of(
                // Beginner
                new SeedPassage(
                        "Morning Habits",
                        "Beginner",
                        "Good habits begin with small steps every morning. Drink a glass of water, open the window for fresh air, and plan three simple goals for the day. When you focus on one clear task at a time, your mind stays calm and steady. Keep your fingers relaxed on the home row keys and let your rhythm grow naturally without rushing.",
                        1
                ),
                new SeedPassage(
                        "Quiet Reading Room",
                        "Beginner",
                        "The quiet room near the garden has a wooden desk, a warm lamp, and shelves full of classic books. Every afternoon, students sit by the window to read stories and write short notes. Learning to type well is much like reading music: steady pace and clean accuracy always matter more than raw speed at the start.",
                        1
                ),
                new SeedPassage(
                        "Weekend Market Walk",
                        "Beginner",
                        "On Saturday morning, the local market comes alive with fresh fruit, warm bread, and bright flowers. Families walk slowly between the stalls, greeting neighbors and choosing apples, carrots, and sweet berries for lunch. Simple words typed with care help build strong muscle memory across every row of the keyboard.",
                        1
                ),
                new SeedPassage(
                        "Steady Desk Posture",
                        "Beginner",
                        "Place both feet flat on the floor and keep your wrists slightly raised above the desk edge. Look straight ahead at the screen rather than down at the keys. Over time, your hands will remember where each letter lives, turning conscious effort into smooth and effortless motion.",
                        1
                ),

                // Intermediate
                new SeedPassage(
                        "Digital Craftsmanship",
                        "Intermediate",
                        "Modern software engineering blends analytical clarity with patient craftsmanship. Whether designing a responsive desktop interface or structuring a local relational database, small decisions accumulate into lasting reliability. Engineers who type fluently spend less mental energy fighting the keyboard and more energy refining system architecture, edge cases, and user experience.",
                        2
                ),
                new SeedPassage(
                        "The Rhythm of Deliberate Practice",
                        "Intermediate",
                        "Improvement rarely happens through mindless repetition alone. Deliberate practice requires immediate feedback, measurable benchmarks, and focused attention on weak patterns. When you notice a recurring mistake on double letters or punctuation marks, slowing down for ten seconds to correct your finger placement pays dividends across hundreds of future words.",
                        2
                ),
                new SeedPassage(
                        "Urban Transit Evolution",
                        "Intermediate",
                        "Cities across the world are rethinking how millions of commuters travel each morning. Electric buses, protected cycling lanes, and integrated ticketing platforms reduce congestion while cutting urban emissions. Behind every smooth transit schedule lies a network of real-time telemetry sensors, predictive routing models, and careful civil planning.",
                        2
                ),
                new SeedPassage(
                        "Focused Deep Work",
                        "Intermediate",
                        "Constant notifications fracture attention and make complex problem solving feel exhausting. Setting aside ninety uninterrupted minutes with a clear objective allows your brain to connect subtle ideas and spot hidden flaws. When distractions fade into the background, steady keyboard flow becomes an effortless extension of clear thinking.",
                        2
                ),

                // Advanced
                new SeedPassage(
                        "Distributed Consensus Systems",
                        "Advanced",
                        "Achieving deterministic agreement across unreliable networks remains one of distributed computing's defining challenges. Algorithms such as Raft and Paxos guarantee safety even amid asymmetric packet loss, transient partitions, and sudden leader crashes; however, engineering teams must still balance tail-latency budgets, snapshot compaction overhead, and clock-drift assumptions under sustained production load.",
                        3
                ),
                new SeedPassage(
                        "Epistemology of Scientific Models",
                        "Advanced",
                        "Every quantitative model is simultaneously an illuminating lens and a deliberate simplification of physical reality. Astrophysicists, econometricians, and climate researchers continually interrogate boundary conditions—asking which nonlinear interactions may be safely linearized, and where tiny parameter uncertainties cascade into qualitatively divergent long-horizon predictions.",
                        3
                ),
                new SeedPassage(
                        "Precision Instrumentation",
                        "Advanced",
                        "High-frequency laboratory instrumentation demands rigorous signal conditioning before analog measurements ever reach digital conversion stages. Differential amplifiers reject common-mode electromagnetic interference, while anti-aliasing filters attenuate spectral artifacts; without disciplined calibration protocols, even the sharpest statistical analysis merely amplifies systematic hardware bias.",
                        3
                ),
                new SeedPassage(
                        "Typography and Cognitive Load",
                        "Advanced",
                        "Well-proportioned typography guides the reader's eye effortlessly across dense technical prose without calling attention to itself. Optimal line length, balanced x-height, generous leading, and restrained contrast ratios collectively minimize saccadic fatigue—enabling sustained comprehension across multi-hour analytical sessions.",
                        3
                ),

                // Programming
                new SeedPassage(
                        "Clean Java Architecture",
                        "Programming",
                        "public final class MetricsCalculator { public static double computeWpm(int correctChars, double elapsedSeconds) { if (elapsedSeconds <= 0.0 || correctChars <= 0) { return 0.0; } double minutes = elapsedSeconds / 60.0; return (correctChars / 5.0) / minutes; } }",
                        3
                ),
                new SeedPassage(
                        "Prepared SQL Queries",
                        "Programming",
                        "String sql = \"SELECT id, username, display_name FROM users WHERE username = ?;\"; try (PreparedStatement stmt = conn.prepareStatement(sql)) { stmt.setString(1, normalizedUsername); try (ResultSet rs = stmt.executeQuery()) { return rs.next() ? mapRow(rs) : null; } }",
                        3
                ),
                new SeedPassage(
                        "Stream Pipelines and Immutability",
                        "Programming",
                        "List<String> topCategories = tests.stream().filter(t -> !t.isPracticeMode() && t.getAccuracy() >= 92.5).map(TypingTest::getPassageCategory).distinct().sorted().toList();",
                        2
                ),
                new SeedPassage(
                        "JavaFX Background Tasks",
                        "Programming",
                        "Task<List<TypingTest>> loadTask = new Task<>() { @Override protected List<TypingTest> call() throws Exception { return testRepository.findByUserId(userId); } }; loadTask.setOnSucceeded(event -> tableView.getItems().setAll(loadTask.getValue())); new Thread(loadTask, \"history-loader\").start();",
                        3
                ),

                // General Knowledge
                new SeedPassage(
                        "The Printing Press Revolution",
                        "General Knowledge",
                        "Around 1440, Johannes Gutenberg combined movable metal type, oil-based ink, and a wooden screw press to transform European literacy. Books that once required months of monastic copying could suddenly be reproduced in days, accelerating scientific exchange, standardized spelling, and public access to shared knowledge across continents.",
                        2
                ),
                new SeedPassage(
                        "Deep Ocean Hydrothermal Vents",
                        "General Knowledge",
                        "Miles beneath the ocean surface, where sunlight never penetrates, mineral-rich hydrothermal vents support thriving ecosystems powered by chemosynthesis rather than photosynthesis. Specialized microbes convert hydrogen sulfide into chemical energy, sustaining giant tube worms, translucent shrimp, and resilient deep-sea crabs in extreme pressure.",
                        2
                ),
                new SeedPassage(
                        "Navigation by Celestial Stars",
                        "General Knowledge",
                        "Long before satellite constellations orbited Earth, Polynesian wayfinders crossed thousands of miles of open Pacific Ocean without magnetic compasses. By memorizing star paths along the horizon, reading subtle ocean swell patterns, and observing seabird flight directions at dawn and dusk, navigators charted islands with remarkable precision.",
                        2
                ),
                new SeedPassage(
                        "The Architecture of Honeycombs",
                        "General Knowledge",
                        "Honeybees construct storage cells in tight hexagonal lattices rather than circles, triangles, or squares. Mathematicians proved centuries later that regular hexagons divide a flat plane into equal-area regions using the minimum possible total perimeter—maximizing honey capacity while conserving the energy required to produce beeswax.",
                        2
                )
        );
    }

    private record SeedPassage(String title, String category, String content, int difficulty) {
    }
}
