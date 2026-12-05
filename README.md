# TypeMaster – Interactive Typing Speed Evaluation System

TypeMaster is a native Java desktop application built with **JavaFX**, **JavaFX CSS**, **Maven**, and **SQLite (JDBC)** for evaluating, tracking, and improving typing speed and accuracy.

---

## Features Implemented

- **Welcome & Authentication (`login.fxml`, `register.fxml`)**
  - User registration and login with input validation (username format, display name length, password strength, password confirmation).
  - Show/hide password toggle.
  - Secure password hashing using **PBKDF2WithHmacSHA256** (120,000 iterations with per-user 16-byte cryptographic salt).
  - Persistent user accounts and logout functionality.
- **Dashboard (`dashboard.fxml`)**
  - Personalized welcome header with Quick Start Test and Practice Mode actions.
  - Live SQLite-backed metrics: Total Tests Completed, Average WPM, Best WPM, Average Accuracy, and Total Practice Time.
  - JavaFX `LineChart` showing WPM and Net WPM progress over time.
  - Recent typing activity table (double-click any record to inspect its full report).
  - Rule-based skill recommendations tailored to actual user performance.
- **Interactive Typing Test & Practice Mode (`typing-test.fxml`)**
  - Dual modes: **Timed Test** (30s, 60s, 2m, 5m) and untimed **Practice Mode**.
  - 36 seeded passages (Short, Medium, and Long) across 5 categories: `Beginner`, `Intermediate`, `Advanced`, `Programming`, and `General Knowledge`, with a dedicated **Length filter** (`All`, `Short`, `Medium`, `Long`).
  - Keyboard shortcuts: `Ctrl+P` to Pause/Resume and `Ctrl+R` to Restart.
  - Real-time character-by-character highlighting (correct, incorrect, current cursor position, remaining text) with auto-scrolling.
  - Live telemetry: Countdown/elapsed timer, Live WPM, Accuracy, Typed/Correct/Incorrect characters, and Progress bar.
  - Controls: Start, Pause, Resume, Restart, and Randomize Passage.
  - Anti-manipulation safeguards: monotonic `System.nanoTime()` active timer, input locking while paused, max 3 pauses per timed test, copy/paste disabled in Timed Test mode, and incomplete/restarted attempts are not recorded.
- **Performance Calculation Engine (`TypingEngine`)**
  - Standard WPM: `(Correct characters / 5) / Time in minutes`
  - Net WPM: `max(0, ((Total characters / 5) - Incorrect characters) / Time in minutes)`
  - Accuracy: `(Correct characters / Total characters typed) × 100`
  - Error percentage, completion percentage, mistyped character frequency analysis, and performance rating (`Beginner`, `Developing`, `Proficient`, `Excellent`, `Elite`).
- **Results & Detailed Report (`results.fxml`)**
  - Final WPM, Net WPM, Accuracy, Error Rate, Character counts, Duration, Completion %, and Rating badge.
  - Side-by-side comparison of the original passage and the user's typed text with inline error highlighting.
  - Expandable Detailed Performance Report with formula breakdown, most-missed characters, and rule-based recommendations.
  - Actions: Retake Test, Try Another Passage, View Detailed Report, and Return to Dashboard.
- **History & Analytics (`history.fxml`)**
  - Filterable test history table by Category and Session Mode (Timed vs Practice), plus **Export CSV**.
  - Three JavaFX Charts: WPM Improvement Over Time (`LineChart`), Accuracy Improvement Over Time (`AreaChart`), and Category Performance Comparison (`BarChart`).
  - Select or double-click any historical test to open its full report.
- **Profile & Preferences (`profile.fxml`)**
  - Account details, lifetime summary metrics, display name editing, and password change flow with show/hide toggles.
  - Persistent preferences: Obsidian & Amber (Dark) / Warm Paper & Graphite (Light) themes, default test duration, and default passage category.

---

## Project Structure

```text
src/
├── main/
│   ├── java/com/typemaster/
│   │   ├── Launcher.java
│   │   ├── Main.java
│   │   ├── config/
│   │   │   ├── AppConfig.java
│   │   │   └── AppContext.java
│   │   ├── controller/
│   │   │   ├── DashboardController.java
│   │   │   ├── HistoryController.java
│   │   │   ├── LoginController.java
│   │   │   ├── MainShellController.java
│   │   │   ├── ProfileController.java
│   │   │   ├── RegisterController.java
│   │   │   ├── ResultsController.java
│   │   │   └── TypingTestController.java
│   │   ├── database/
│   │   │   ├── DatabaseConnection.java
│   │   │   ├── DatabaseInitializer.java
│   │   │   ├── PassageRepository.java
│   │   │   ├── TestRepository.java
│   │   │   └── UserRepository.java
│   │   ├── model/
│   │   │   ├── Passage.java
│   │   │   ├── Recommendation.java
│   │   │   ├── TypingResult.java
│   │   │   ├── TypingStatistics.java
│   │   │   ├── TypingTest.java
│   │   │   ├── User.java
│   │   │   └── UserPreferences.java
│   │   ├── service/
│   │   │   ├── AuthenticationService.java
│   │   │   ├── RecommendationService.java
│   │   │   ├── StatisticsService.java
│   │   │   └── TypingEngine.java
│   │   └── util/
│   │       ├── NavigationManager.java
│   │       ├── PasswordUtil.java
│   │       └── ValidationUtil.java
│   └── resources/
│       ├── css/
│       │   ├── components.css
│       │   ├── dashboard.css
│       │   ├── main.css
│       │   └── typing-test.css
│       └── fxml/
│           ├── dashboard.fxml
│           ├── history.fxml
│           ├── login.fxml
│           ├── main-shell.fxml
│           ├── profile.fxml
│           ├── register.fxml
│           ├── results.fxml
│           └── typing-test.fxml
└── test/java/com/typemaster/
    ├── database/DatabaseIntegrationTest.java
    ├── service/TypingEngineTest.java
    └── util/PasswordAndValidationTest.java
```

---

## Database Setup

No manual database installation is required. On application startup, `DatabaseInitializer.initialize()` automatically:

1. Creates the SQLite database file at `~/.typemaster/typemaster.db` (configurable via `-Dtypemaster.db.path=<path>`).
2. Enables `PRAGMA foreign_keys = ON` and `PRAGMA busy_timeout = 5000`.
3. Creates the 5 tables: `users`, `passages`, `typing_tests`, `typing_statistics`, and `user_preferences`.
4. Seeds 36 Short, Medium, and Long passages across all 5 categories (inserting any missing titles on startup).

---

## Prerequisites & How to Run

- **JDK**: Java 17 or higher (verified on Microsoft OpenJDK 17.0.21.1)
- **Build Tool**: Apache Maven 3.8+ (verified on Maven 3.10.0)

### 1. Run Unit & Integration Tests
```bash
mvn test
```

### 2. Launch the Desktop Application
```bash
mvn javafx:run
```
