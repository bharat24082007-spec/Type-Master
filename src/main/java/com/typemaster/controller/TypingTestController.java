package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.Passage;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;
import com.typemaster.model.UserPreferences;
import com.typemaster.util.NavigationManager;
import javafx.animation.AnimationTimer;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextFormatter;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;
import javafx.util.StringConverter;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Controller for the interactive Typing Test & Practice Mode arena.
 * Provides real-time character evaluation, monotonic timing, pause locking,
 * passage length filtering (Short/Medium/Long), keyboard shortcuts, and DB persistence.
 */
public class TypingTestController {

    private enum TestState {
        READY,
        RUNNING,
        PAUSED,
        FINISHED
    }

    private static final String LENGTH_ALL = "All";
    private static final String LENGTH_SHORT = "Short";
    private static final String LENGTH_MEDIUM = "Medium";
    private static final String LENGTH_LONG = "Long";

    private final NavigationManager navigation;
    private final AppContext context;
    private boolean practiceMode;
    private final String preferredCategory;
    private final Passage preferredPassage;
    private final Integer preferredDuration;
    private final String preferredLength;

    @FXML private Button timedModeBtn;
    @FXML private Button practiceModeBtn;
    @FXML private ComboBox<String> categoryCombo;
    @FXML private ComboBox<String> lengthCombo;
    @FXML private ComboBox<Passage> passageCombo;
    @FXML private ComboBox<Integer> durationCombo;
    @FXML private VBox durationBox;
    @FXML private Button shufflePassageBtn;
    @FXML private Label statusBanner;

    @FXML private Label timerTitleLabel;
    @FXML private Label timerLabel;
    @FXML private Label liveWpmLabel;
    @FXML private Label liveAccuracyLabel;
    @FXML private Label typedCharsLabel;
    @FXML private Label correctCharsLabel;
    @FXML private Label incorrectCharsLabel;

    @FXML private Label passageMetaLabel;
    @FXML private ProgressBar progressBar;
    @FXML private Label progressPctLabel;

    @FXML private HBox pausedBanner;
    @FXML private Label pausedMessageLabel;
    @FXML private VBox passageCard;
    @FXML private ScrollPane passageScrollPane;
    @FXML private TextFlow passageTextFlow;
    @FXML private Label stateHintLabel;
    @FXML private Label integrityHintLabel;
    @FXML private TextArea typingInputArea;

    @FXML private Button startButton;
    @FXML private Button pauseResumeButton;
    @FXML private Button restartButton;
    @FXML private Button finishEarlyButton;

    private final List<Text> charNodes = new ArrayList<>();
    private Passage activePassage;
    private String targetText = "";
    private int selectedDurationSeconds = 60;

    private TestState state = TestState.READY;
    private long activeStartNanos = 0L;
    private long accumulatedActiveNanos = 0L;
    private int pauseCount = 0;
    private boolean suppressingInputListener = false;
    private boolean suppressingFilterListeners = false;
    private int lastStyledLength = 0;
    private AnimationTimer timerLoop;

    public TypingTestController(
            NavigationManager navigation,
            AppContext context,
            boolean practiceMode,
            String preferredCategory,
            Passage preferredPassage,
            Integer preferredDuration,
            String preferredLength) {
        this.navigation = navigation;
        this.context = context;
        this.practiceMode = practiceMode;
        this.preferredCategory = preferredCategory;
        this.preferredPassage = preferredPassage;
        this.preferredDuration = preferredDuration;
        this.preferredLength = preferredLength;
    }

    @FXML
    public void initialize() {
        setupControls();
        setupInputProtection();
        setupTimerLoop();
        navigation.setActiveNavigationGuard(this::cleanupTimer);

        applyPreferencesDefaults();
        updateModeUI();
        loadCategoriesAndInitialPassages();
    }

    private void setupControls() {
        categoryCombo.getItems().setAll(AppConfig.PASSAGE_CATEGORIES);
        lengthCombo.getItems().setAll(LENGTH_ALL, LENGTH_SHORT, LENGTH_MEDIUM, LENGTH_LONG);

        durationCombo.getItems().setAll(AppConfig.TEST_DURATIONS_SECONDS);
        durationCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer sec) {
                return sec == null ? "" : AppConfig.formatDurationLabel(sec);
            }

            @Override
            public Integer fromString(String s) {
                return 60;
            }
        });

        categoryCombo.valueProperty().addListener((obs, oldCat, newCat) -> {
            if (!suppressingFilterListeners && newCat != null && !newCat.equals(oldCat)) {
                loadPassagesForCategoryAndLength(newCat, lengthCombo.getValue(), null);
            }
        });

        lengthCombo.valueProperty().addListener((obs, oldLen, newLen) -> {
            if (!suppressingFilterListeners && newLen != null && !newLen.equals(oldLen)) {
                loadPassagesForCategoryAndLength(categoryCombo.getValue(), newLen, null);
            }
        });

        passageCombo.valueProperty().addListener((obs, oldP, newP) -> {
            if (newP != null && (activePassage == null || newP.getId() != activePassage.getId())) {
                selectPassage(newP);
            }
        });

        durationCombo.valueProperty().addListener((obs, oldDur, newDur) -> {
            if (newDur != null) {
                selectedDurationSeconds = newDur;
                if (state == TestState.READY && !practiceMode) {
                    timerLabel.setText(AppConfig.formatClock(selectedDurationSeconds));
                }
            }
        });

        passageCard.setOnMouseClicked(e -> {
            if (state != TestState.PAUSED && state != TestState.FINISHED) {
                typingInputArea.requestFocus();
            }
        });
    }

    private void setupInputProtection() {
        typingInputArea.setTextFormatter(new TextFormatter<>(change -> {
            if (suppressingInputListener) {
                return change;
            }
            if (state == TestState.PAUSED || state == TestState.FINISHED) {
                return null;
            }
            String newText = change.getControlNewText();
            if (!practiceMode && change.isContentChange() && change.getText().length() > 1) {
                return null;
            }
            if (newText.contains("\n") || newText.contains("\r")) {
                String cleaned = change.getText().replace("\r", "").replace("\n", "");
                change.setText(cleaned);
                newText = change.getControlNewText();
            }
            if (targetText.isEmpty() || newText.length() > targetText.length()) {
                return null;
            }
            return change;
        }));

        typingInputArea.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (!practiceMode && event.isControlDown() && event.getCode() == KeyCode.V) {
                event.consume();
                showBanner("Paste is disabled during Timed Tests to keep results authentic.", true);
                return;
            }
            if (event.isControlDown() && event.getCode() == KeyCode.P) {
                event.consume();
                if (state == TestState.RUNNING || state == TestState.PAUSED) {
                    handlePauseResume();
                }
                return;
            }
            if (event.isControlDown() && event.getCode() == KeyCode.R) {
                event.consume();
                handleRestart();
            }
        });

        typingInputArea.textProperty().addListener((obs, oldVal, newVal) -> {
            if (suppressingInputListener || state == TestState.FINISHED || state == TestState.PAUSED) {
                return;
            }
            if (state == TestState.READY && newVal != null && !newVal.isEmpty()) {
                beginRunning();
            }
            updateCharacterHighlightsAndStats(newVal == null ? "" : newVal);
            if (state == TestState.RUNNING && newVal != null && newVal.length() >= targetText.length() && !targetText.isEmpty()) {
                completeSession();
            }
        });
    }

    private void setupTimerLoop() {
        timerLoop = new AnimationTimer() {
            @Override
            public void handle(long now) {
                if (state != TestState.RUNNING) {
                    return;
                }
                double elapsedSeconds = getCurrentElapsedSeconds(now);
                if (!practiceMode) {
                    double remaining = Math.max(0.0, selectedDurationSeconds - elapsedSeconds);
                    timerLabel.setText(AppConfig.formatClock(remaining));
                    updateTimerStyle(remaining);
                    updateLiveMetrics(typingInputArea.getText(), Math.max(0.5, elapsedSeconds));
                    if (remaining <= 0.0) {
                        completeSession();
                    }
                } else {
                    timerLabel.setText(AppConfig.formatClock(elapsedSeconds));
                    updateLiveMetrics(typingInputArea.getText(), Math.max(0.5, elapsedSeconds));
                }
            }
        };
    }

    private void applyPreferencesDefaults() {
        UserPreferences prefs = context.getAuthenticationService().getCurrentPreferences();
        int dur = preferredDuration != null ? preferredDuration : (prefs != null ? prefs.getDefaultDuration() : 60);
        if (!AppConfig.TEST_DURATIONS_SECONDS.contains(dur)) {
            dur = 60;
        }
        selectedDurationSeconds = dur;
        durationCombo.setValue(dur);

        String cat = preferredCategory;
        if (cat == null || !AppConfig.PASSAGE_CATEGORIES.contains(cat)) {
            cat = prefs != null && AppConfig.PASSAGE_CATEGORIES.contains(prefs.getDefaultCategory())
                    ? prefs.getDefaultCategory()
                    : "Intermediate";
        }
        suppressingFilterListeners = true;
        categoryCombo.setValue(cat);
        lengthCombo.setValue(preferredLength != null ? preferredLength : LENGTH_ALL);
        suppressingFilterListeners = false;
    }

    private void loadCategoriesAndInitialPassages() {
        String initialCat = preferredPassage != null ? preferredPassage.getCategory() : categoryCombo.getValue();
        suppressingFilterListeners = true;
        categoryCombo.setValue(initialCat);
        suppressingFilterListeners = false;
        loadPassagesForCategoryAndLength(initialCat, lengthCombo.getValue(), preferredPassage);
    }

    private void loadPassagesForCategoryAndLength(String category, String lengthFilter, Passage preferred) {
        Task<List<Passage>> task = new Task<>() {
            @Override
            protected List<Passage> call() throws Exception {
                List<Passage> list = context.getPassageRepository().findByCategoryAndLength(category, lengthFilter);
                if (list.isEmpty()) {
                    list = context.getPassageRepository().findByCategory(category);
                }
                return list;
            }
        };
        task.setOnSucceeded(e -> {
            List<Passage> list = task.getValue();
            passageCombo.getItems().setAll(list);
            if (!list.isEmpty()) {
                Passage toSelect = list.get(0);
                if (preferred != null) {
                    toSelect = list.stream()
                            .filter(p -> p.getId() == preferred.getId())
                            .findFirst()
                            .orElse(list.get(0));
                }
                passageCombo.setValue(toSelect);
                selectPassage(toSelect);
            }
        });
        task.setOnFailed(e -> showBanner("Failed to load passages: " + task.getException().getMessage(), true));
        Thread worker = new Thread(task, "passage-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void selectPassage(Passage passage) {
        this.activePassage = passage;
        this.targetText = passage.getContent() == null ? "" : passage.getContent().trim();
        buildPassageCharNodes();
        resetTestState();
        passageMetaLabel.setText(String.format("%s  •  %s (%s)  •  %d words (%d chars)",
                passage.getTitle(), passage.getCategory(), passage.getLengthLabel(),
                passage.getWordCount(), targetText.length()));
    }

    private void buildPassageCharNodes() {
        charNodes.clear();
        passageTextFlow.getChildren().clear();
        for (int i = 0; i < targetText.length(); i++) {
            Text t = new Text(String.valueOf(targetText.charAt(i)));
            t.getStyleClass().addAll("char-base", i == 0 ? "char-current" : "char-remaining");
            charNodes.add(t);
        }
        passageTextFlow.getChildren().addAll(charNodes);
        lastStyledLength = 0;
    }

    private void resetTestState() {
        timerLoop.stop();
        state = TestState.READY;
        activeStartNanos = 0L;
        accumulatedActiveNanos = 0L;
        pauseCount = 0;

        hideBanner();
        pausedBanner.setVisible(false);
        pausedBanner.setManaged(false);
        passageCard.getStyleClass().remove("passage-card-active");

        suppressingInputListener = true;
        typingInputArea.clear();
        typingInputArea.setEditable(true);
        suppressingInputListener = false;

        for (int i = 0; i < charNodes.size(); i++) {
            updateNodeStyle(i, i == 0 ? "char-current" : "char-remaining");
        }
        lastStyledLength = 0;
        passageScrollPane.setVvalue(0.0);

        timerLabel.getStyleClass().removeAll("timer-warning", "timer-critical");
        timerLabel.setText(practiceMode ? "00:00" : AppConfig.formatClock(selectedDurationSeconds));
        liveWpmLabel.setText("0.0");
        liveAccuracyLabel.setText("0.0%");
        typedCharsLabel.setText("0");
        correctCharsLabel.setText("0");
        incorrectCharsLabel.setText("0");
        progressBar.setProgress(0.0);
        progressPctLabel.setText("0%");

        setConfigLocked(false);
        startButton.setDisable(false);
        startButton.setText(practiceMode ? "Start Practice" : "Start Test");
        pauseResumeButton.setDisable(true);
        pauseResumeButton.setText("Pause");
        finishEarlyButton.setVisible(practiceMode);
        finishEarlyButton.setManaged(practiceMode);
        finishEarlyButton.setDisable(true);
        stateHintLabel.setText("Click Start or begin typing below to start the timer");

        Platform.runLater(() -> typingInputArea.requestFocus());
    }

    private void beginRunning() {
        if (state == TestState.RUNNING || activePassage == null) {
            return;
        }
        hideBanner();
        state = TestState.RUNNING;
        activeStartNanos = System.nanoTime();
        timerLoop.start();

        setConfigLocked(true);
        passageCard.getStyleClass().add("passage-card-active");
        startButton.setDisable(true);
        pauseResumeButton.setDisable(false);
        pauseResumeButton.setText("Pause");
        finishEarlyButton.setDisable(false);
        stateHintLabel.setText(practiceMode ? "Practice active — take your time and focus on precision"
                : "Test running — keep your eyes on the highlighted passage");
        typingInputArea.setEditable(true);
        typingInputArea.requestFocus();
    }

    @FXML
    private void handleStart() {
        if (state == TestState.READY) {
            beginRunning();
        } else if (state == TestState.PAUSED) {
            handlePauseResume();
        }
    }

    @FXML
    private void handlePauseResume() {
        if (state == TestState.RUNNING) {
            if (!practiceMode && pauseCount >= AppConfig.MAX_PAUSES_PER_TEST) {
                showBanner("Pause limit reached (" + AppConfig.MAX_PAUSES_PER_TEST + " pauses max per timed test).", true);
                return;
            }
            accumulatedActiveNanos += (System.nanoTime() - activeStartNanos);
            timerLoop.stop();
            state = TestState.PAUSED;
            if (!practiceMode) {
                pauseCount++;
            }

            typingInputArea.setEditable(false);
            pausedBanner.setVisible(true);
            pausedBanner.setManaged(true);
            String remainingPauses = practiceMode
                    ? "Practice Paused — input locked until resumed."
                    : String.format("Test Paused (%d/%d pauses used) — input locked to prevent manipulation.",
                    pauseCount, AppConfig.MAX_PAUSES_PER_TEST);
            pausedMessageLabel.setText(remainingPauses);
            pauseResumeButton.setText("Resume");
            stateHintLabel.setText("Paused — click Resume or press Ctrl+P");
        } else if (state == TestState.PAUSED) {
            pausedBanner.setVisible(false);
            pausedBanner.setManaged(false);
            state = TestState.RUNNING;
            activeStartNanos = System.nanoTime();
            typingInputArea.setEditable(true);
            typingInputArea.requestFocus();
            pauseResumeButton.setText("Pause");
            stateHintLabel.setText("Resumed — keep typing");
            timerLoop.start();
        }
    }

    @FXML
    private void handleRestart() {
        resetTestState();
    }

    @FXML
    private void handleFinishPractice() {
        if (practiceMode && (state == TestState.RUNNING || state == TestState.PAUSED)) {
            completeSession();
        }
    }

    @FXML
    private void handleRandomPassage() {
        if (state == TestState.RUNNING || state == TestState.PAUSED) {
            return;
        }
        List<Passage> currentPool = new ArrayList<>(passageCombo.getItems());
        if (currentPool.size() > 1 && activePassage != null) {
            List<Passage> others = currentPool.stream()
                    .filter(p -> p.getId() != activePassage.getId())
                    .toList();
            if (!others.isEmpty()) {
                Passage picked = others.get(ThreadLocalRandom.current().nextInt(others.size()));
                passageCombo.setValue(picked);
                selectPassage(picked);
                return;
            }
        }
        String category = categoryCombo.getValue();
        Long excludeId = activePassage != null ? activePassage.getId() : null;
        Task<Passage> task = new Task<>() {
            @Override
            protected Passage call() throws Exception {
                return context.getPassageRepository().findRandomByCategory(category, excludeId).orElse(null);
            }
        };
        task.setOnSucceeded(e -> {
            Passage random = task.getValue();
            if (random != null) {
                passageCombo.setValue(random);
                selectPassage(random);
            }
        });
        Thread worker = new Thread(task, "random-passage-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleSelectTimedMode() {
        if (state == TestState.RUNNING || state == TestState.PAUSED) {
            showBanner("Restart or finish the current session before switching modes.", true);
            return;
        }
        practiceMode = false;
        updateModeUI();
        resetTestState();
    }

    @FXML
    private void handleSelectPracticeMode() {
        if (state == TestState.RUNNING || state == TestState.PAUSED) {
            showBanner("Restart or finish the current session before switching modes.", true);
            return;
        }
        practiceMode = true;
        updateModeUI();
        resetTestState();
    }

    private void updateModeUI() {
        timedModeBtn.getStyleClass().remove("mode-pill-selected");
        practiceModeBtn.getStyleClass().remove("mode-pill-selected");
        if (practiceMode) {
            practiceModeBtn.getStyleClass().add("mode-pill-selected");
            durationBox.setVisible(false);
            durationBox.setManaged(false);
            timerTitleLabel.setText("ELAPSED");
            integrityHintLabel.setText("Practice Mode: untimed session, pauses unlimited");
        } else {
            timedModeBtn.getStyleClass().add("mode-pill-selected");
            durationBox.setVisible(true);
            durationBox.setManaged(true);
            timerTitleLabel.setText("TIME LEFT");
            integrityHintLabel.setText("Timed Mode: copy/paste disabled, max 3 pauses");
        }
    }

    private void updateCharacterHighlightsAndStats(String typed) {
        int typedLen = Math.min(typed.length(), targetText.length());
        int rangeEnd = Math.min(targetText.length(), Math.max(typedLen, lastStyledLength) + 1);
        int rangeStart = Math.max(0, Math.min(typedLen, lastStyledLength) - 1);

        for (int i = rangeStart; i < rangeEnd; i++) {
            if (i < typedLen) {
                boolean match = typed.charAt(i) == targetText.charAt(i);
                updateNodeStyle(i, match ? "char-correct" : "char-incorrect");
            } else if (i == typedLen) {
                updateNodeStyle(i, "char-current");
            } else {
                updateNodeStyle(i, "char-remaining");
            }
        }
        lastStyledLength = typedLen;
        scrollToCursor(typedLen);

        double elapsed = state == TestState.RUNNING
                ? getCurrentElapsedSeconds(System.nanoTime())
                : accumulatedActiveNanos / 1_000_000_000.0;
        updateLiveMetrics(typed, elapsed > 0.0 ? Math.max(0.5, elapsed) : 0.0);
    }

    private void updateNodeStyle(int index, String stateClass) {
        if (index < 0 || index >= charNodes.size()) {
            return;
        }
        Text node = charNodes.get(index);
        node.getStyleClass().removeAll("char-correct", "char-incorrect", "char-current", "char-remaining");
        node.getStyleClass().add(stateClass);
    }

    private void scrollToCursor(int cursorIndex) {
        if (charNodes.isEmpty() || passageScrollPane.getContent() == null) {
            return;
        }
        int clamped = Math.min(cursorIndex, charNodes.size() - 1);
        Text cursorNode = charNodes.get(clamped);
        double totalHeight = passageTextFlow.getBoundsInLocal().getHeight();
        double viewportHeight = passageScrollPane.getViewportBounds().getHeight();
        if (totalHeight <= viewportHeight || totalHeight <= 0) {
            return;
        }
        double nodeY = cursorNode.getBoundsInParent().getMinY();
        double targetV = Math.max(0.0, Math.min(1.0, (nodeY - viewportHeight * 0.35) / (totalHeight - viewportHeight)));
        passageScrollPane.setVvalue(targetV);
    }

    private void updateLiveMetrics(String typed, double elapsedSeconds) {
        int configuredDur = practiceMode ? 0 : selectedDurationSeconds;
        TypingResult res = context.getTypingEngine().evaluate(targetText, typed, elapsedSeconds, configuredDur);
        liveWpmLabel.setText(String.format("%.1f", res.getWpm()));
        liveAccuracyLabel.setText(String.format("%.1f%%", res.getAccuracy()));
        typedCharsLabel.setText(String.valueOf(res.getTotalCharsTyped()));
        correctCharsLabel.setText(String.valueOf(res.getCorrectChars()));
        incorrectCharsLabel.setText(String.valueOf(res.getIncorrectChars()));
        progressBar.setProgress(res.getCompletionPercentage() / 100.0);
        progressPctLabel.setText(String.format("%.0f%%", res.getCompletionPercentage()));
    }

    private void updateTimerStyle(double remainingSeconds) {
        timerLabel.getStyleClass().removeAll("timer-warning", "timer-critical");
        if (remainingSeconds <= 10.0) {
            timerLabel.getStyleClass().add("timer-critical");
        } else if (remainingSeconds <= 20.0) {
            timerLabel.getStyleClass().add("timer-warning");
        }
    }

    private double getCurrentElapsedSeconds(long nowNanos) {
        long totalNanos = accumulatedActiveNanos;
        if (state == TestState.RUNNING && activeStartNanos > 0L) {
            totalNanos += Math.max(0L, nowNanos - activeStartNanos);
        }
        return totalNanos / 1_000_000_000.0;
    }

    private void completeSession() {
        if (state == TestState.FINISHED) {
            return;
        }
        long now = System.nanoTime();
        if (state == TestState.RUNNING && activeStartNanos > 0L) {
            accumulatedActiveNanos += Math.max(0L, now - activeStartNanos);
        }
        timerLoop.stop();
        state = TestState.FINISHED;
        typingInputArea.setEditable(false);
        pauseResumeButton.setDisable(true);
        finishEarlyButton.setDisable(true);

        double elapsedSeconds = Math.max(0.5, accumulatedActiveNanos / 1_000_000_000.0);
        if (!practiceMode && elapsedSeconds > selectedDurationSeconds) {
            elapsedSeconds = selectedDurationSeconds;
        }
        String finalTyped = typingInputArea.getText() == null ? "" : typingInputArea.getText();
        int configuredDur = practiceMode ? (int) Math.round(elapsedSeconds) : selectedDurationSeconds;

        TypingResult result = context.getTypingEngine().evaluate(targetText, finalTyped, elapsedSeconds, configuredDur);
        if (result.getTotalCharsTyped() == 0) {
            showBanner("Time expired with 0 characters typed. This attempt was not saved to your statistics.", true);
            state = TestState.READY;
            setConfigLocked(false);
            restartButton.setDisable(false);
            startButton.setDisable(false);
            typingInputArea.setEditable(true);
            return;
        }

        User user = context.getAuthenticationService().getCurrentUser();
        TypingTest record = context.getTypingEngine().buildTypingTest(user, activePassage, finalTyped, result, practiceMode);

        stateHintLabel.setText("Saving results...");
        Task<TypingTest> saveTask = new Task<>() {
            @Override
            protected TypingTest call() throws Exception {
                return context.getStatisticsService().saveCompletedTest(record);
            }
        };

        saveTask.setOnSucceeded(e -> {
            TypingTest saved = saveTask.getValue();
            navigation.navigateToResults(saved, result, activePassage, false);
        });

        saveTask.setOnFailed(e -> {
            Throwable ex = saveTask.getException();
            showBanner("Test completed, but failed to save to database: "
                    + (ex != null ? ex.getMessage() : "Unknown error"), true);
            if (ex != null) {
                ex.printStackTrace();
            }
            navigation.navigateToResults(record, result, activePassage, false);
        });

        Thread worker = new Thread(saveTask, "save-test-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void setConfigLocked(boolean locked) {
        categoryCombo.setDisable(locked);
        lengthCombo.setDisable(locked);
        passageCombo.setDisable(locked);
        durationCombo.setDisable(locked);
        shufflePassageBtn.setDisable(locked);
        timedModeBtn.setDisable(locked);
        practiceModeBtn.setDisable(locked);
    }

    private void cleanupTimer() {
        if (timerLoop != null) {
            timerLoop.stop();
        }
    }

    private void showBanner(String msg, boolean isError) {
        statusBanner.getStyleClass().removeAll("error-banner", "success-banner");
        statusBanner.getStyleClass().add(isError ? "error-banner" : "success-banner");
        statusBanner.setText(msg);
        statusBanner.setVisible(true);
        statusBanner.setManaged(true);
    }

    private void hideBanner() {
        statusBanner.setVisible(false);
        statusBanner.setManaged(false);
    }
}
