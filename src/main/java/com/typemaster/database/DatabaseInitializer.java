package com.typemaster.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Initializes the SQLite database schema and seeds default typing passages
 * (Short, Medium, and Long across all five categories).
 */
public final class DatabaseInitializer {

    private DatabaseInitializer() {
    }

    public static void initialize() throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            createTables(conn);
            seedMissingPassages(conn);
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

    private static void seedMissingPassages(Connection conn) throws SQLException {
        Set<String> existingTitles = new HashSet<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT title FROM passages")) {
            while (rs.next()) {
                existingTitles.add(rs.getString(1));
            }
        }

        List<SeedPassage> missing = buildDefaultPassages().stream()
                .filter(p -> !existingTitles.contains(p.title()))
                .toList();

        if (missing.isEmpty()) {
            return;
        }

        String sql = """
                INSERT INTO passages (title, category, content, word_count, difficulty_level)
                VALUES (?, ?, ?, ?, ?)
                """;
        boolean previousAutoCommit = conn.getAutoCommit();
        conn.setAutoCommit(false);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (SeedPassage seed : missing) {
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
                // ================= BEGINNER =================
                // Short
                new SeedPassage(
                        "Quick Warmup",
                        "Beginner",
                        "Keep your fingers light on the home row keys and type each word with a calm and steady rhythm.",
                        1
                ),
                new SeedPassage(
                        "Simple Sunlit Morning",
                        "Beginner",
                        "A warm breeze fills the quiet kitchen while fresh tea cools beside an open notebook on the wooden table.",
                        1
                ),
                new SeedPassage(
                        "Clean Keystrokes",
                        "Beginner",
                        "Slow and accurate practice builds lasting speed faster than rushing through easy words with careless mistakes.",
                        1
                ),
                // Medium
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
                // Long
                new SeedPassage(
                        "The Coastal Train Ride",
                        "Beginner",
                        "Early in the morning, the small blue train leaves the station near the harbor and follows the curved rocky coast. Through the wide glass windows, travelers watch fishing boats drift across calm water while gulls circle above the white lighthouse. Inside the carriage, a student opens a small laptop and writes letters to friends back home. Each clear sentence flows easily because there is no rush, only steady attention to the gentle rhythm of the journey and the quiet sound of keys tapping along the tracks.",
                        1
                ),

                // ================= INTERMEDIATE =================
                // Short
                new SeedPassage(
                        "Brief Focus Sprint",
                        "Intermediate",
                        "Clear thinking shows up in clean writing; reduce friction between thought and screen through deliberate daily practice.",
                        2
                ),
                new SeedPassage(
                        "Design Precision",
                        "Intermediate",
                        "Great software rarely feels loud. Thoughtful spacing, readable contrast, and predictable navigation make everyday tools a pleasure to use.",
                        2
                ),
                // Medium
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
                // Long
                new SeedPassage(
                        "Anatomy of Reliable Software",
                        "Intermediate",
                        "Every dependable desktop application rests on dozens of quiet engineering habits that users rarely notice directly. Input validation guards against empty submissions, background worker threads keep the visual interface responsive during database queries, and clear error messages guide people when something unexpected occurs. Over weeks of real usage, these disciplined choices separate fragile prototypes from trustworthy tools. When you pair clean internal structure with thoughtful visual hierarchy, both the developer maintaining the codebase and the person using the software every day benefit from the clarity.",
                        2
                ),

                // ================= ADVANCED =================
                // Short
                new SeedPassage(
                        "Asymptotic Bounds",
                        "Advanced",
                        "Amortized constant-time lookups hinge on well-distributed hash functions, disciplined load-factor thresholds, and collision-resilient probing.",
                        3
                ),
                new SeedPassage(
                        "Concurrency Invariants",
                        "Advanced",
                        "Lock-free ring buffers eliminate mutex contention across producer-consumer threads, provided memory-ordering barriers remain rigorously enforced.",
                        3
                ),
                // Medium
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
                // Long
                new SeedPassage(
                        "Fault Tolerance at Scale",
                        "Advanced",
                        "Resilient infrastructure assumes that individual disks, network switches, and power supplies will inevitably fail at the most inconvenient moment. Rather than chasing the illusion of zero hardware faults, systems architects design graceful degradation paths: idempotent retry semantics with exponential backoff, jittered circuit breakers that prevent thundering herds, and immutable append-only event logs capable of reconstructing consistent state after abrupt restarts. Observability pipelines—combining structured telemetry, latency percentiles, and distributed trace spans—transform opaque production anomalies into diagnosable engineering problems.",
                        3
                ),

                // ================= PROGRAMMING =================
                // Short
                new SeedPassage(
                        "Lambda Filter Snippet",
                        "Programming",
                        "List<String> valid = items.stream().filter(s -> s != null && !s.isBlank()).map(String::trim).toList();",
                        2
                ),
                new SeedPassage(
                        "Atomic Counter Guard",
                        "Programming",
                        "if (elapsedMillis <= 0L) { return 0.0; } return (correctChars / 5.0) / (elapsedMillis / 60000.0);",
                        2
                ),
                // Medium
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
                // Long
                new SeedPassage(
                        "Transactional Repository Pattern",
                        "Programming",
                        "try (Connection conn = DatabaseConnection.getConnection()) { boolean prev = conn.getAutoCommit(); conn.setAutoCommit(false); try (PreparedStatement ps = conn.prepareStatement(insertSql)) { ps.setLong(1, userId); ps.setDouble(2, wpm); ps.setDouble(3, accuracy); ps.setString(4, category); ps.executeUpdate(); recomputeStatistics(conn, userId); conn.commit(); } catch (SQLException ex) { conn.rollback(); throw ex; } finally { conn.setAutoCommit(prev); } }",
                        3
                ),

                // ================= GENERAL KNOWLEDGE =================
                // Short
                new SeedPassage(
                        "Light Speed Constant",
                        "General Knowledge",
                        "Light travels through a vacuum at nearly three hundred thousand kilometers per second, crossing Earth to the Moon in just over one second.",
                        2
                ),
                new SeedPassage(
                        "The Rosetta Stone",
                        "General Knowledge",
                        "Discovered in 1799, the Rosetta Stone carried the same royal decree in three scripts, unlocking ancient Egyptian hieroglyphs for modern historians.",
                        2
                ),
                // Medium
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
                ),
                // Long
                new SeedPassage(
                        "The Invention of Standard Time Zones",
                        "General Knowledge",
                        "Before the expansion of transcontinental railways in the nineteenth century, nearly every town set its clocks independently by local solar noon. Noon in one city differed by several minutes from a neighboring town fifty miles away, turning train schedules and telegraph coordination into a logistical puzzle. In 1884, delegates gathered in Washington to establish twenty-four global time zones anchored to the prime meridian at Greenwich, creating a synchronized framework that still coordinates global aviation, financial markets, and digital communications today.",
                        2
                )
        );
    }

    private record SeedPassage(String title, String category, String content, int difficulty) {
    }
}
