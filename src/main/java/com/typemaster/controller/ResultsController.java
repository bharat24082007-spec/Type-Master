package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.Passage;
import com.typemaster.model.Recommendation;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingTest;
import com.typemaster.util.NavigationManager;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.scene.text.TextFlow;

import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Controller for displaying test results, passage diff comparison, and detailed diagnostic reports.
 */
public class ResultsController {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private final NavigationManager navigation;
    private final AppContext context;
    private final TypingTest test;
    private final TypingResult resultSnapshot;
    private final Passage passage;
    private final boolean fromHistory;

    @FXML private ScrollPane rootScrollPane;
    @FXML private Label headerTitleLabel;
    @FXML private Label ratingPillLabel;
    @FXML private Label passageSubtitleLabel;
    @FXML private Button detailedReportBtn;
    @FXML private Button backHistoryBtn;

    @FXML private Label finalWpmLabel;
    @FXML private Label netWpmHintLabel;
    @FXML private Label accuracyLabel;
    @FXML private Label errorPctHintLabel;
    @FXML private Label totalCharsLabel;
    @FXML private Label charBreakdownLabel;
    @FXML private Label durationLabel;
    @FXML private Label completionHintLabel;

    @FXML private TextFlow originalTextFlow;
    @FXML private TextFlow typedDiffTextFlow;
    @FXML private VBox detailedReportPane;
    @FXML private Label formulaWpmLabel;
    @FXML private Label formulaNetWpmLabel;
    @FXML private Label formulaAccuracyLabel;
    @FXML private Label mistypedSummaryLabel;
    @FXML private VBox recommendationsContainer;

    private boolean reportExpanded = false;

    public ResultsController(
            NavigationManager navigation,
            AppContext context,
            TypingTest test,
            TypingResult resultSnapshot,
            Passage passage,
            boolean fromHistory) {
        this.navigation = navigation;
        this.context = context;
        this.test = test;
        this.resultSnapshot = resultSnapshot;
        this.passage = passage;
        this.fromHistory = fromHistory;
    }

    @FXML
    public void initialize() {
        populateSummary();
        populateVisualComparison();
        populateDetailedReport();

        if (fromHistory) {
            backHistoryBtn.setVisible(true);
            backHistoryBtn.setManaged(true);
            setDetailedReportVisible(true);
        }
    }

    private void populateSummary() {
        String modeStr = test.isPracticeMode() ? "Practice Session" : "Timed Speed Test";
        headerTitleLabel.setText(fromHistory ? "Historical Report" : modeStr + " Complete");

        String dateText = test.getCompletedAt() != null ? test.getCompletedAt().format(DATE_FORMAT) : "Just now";
        passageSubtitleLabel.setText(String.format("%s  •  Category: %s  •  %s  •  Recorded: %s",
                test.getPassageTitle(), test.getPassageCategory(), modeStr, dateText));

        String rating = test.getPerformanceRating() == null ? "Beginner" : test.getPerformanceRating();
        ratingPillLabel.setText(rating);
        ratingPillLabel.getStyleClass().removeAll(
                "rating-elite", "rating-excellent", "rating-proficient", "rating-developing", "rating-beginner", "rating-incomplete");
        ratingPillLabel.getStyleClass().add("rating-" + rating.toLowerCase());

        finalWpmLabel.setText(String.format("%.1f WPM", test.getGrossWpm()));
        netWpmHintLabel.setText(String.format("Net WPM: %.1f", test.getNetWpm()));

        accuracyLabel.setText(String.format("%.1f%%", test.getAccuracy()));
        errorPctHintLabel.setText(String.format("Error Rate: %.1f%%", test.getErrorPercentage()));

        totalCharsLabel.setText(String.valueOf(test.getTotalChars()));
        charBreakdownLabel.setText(String.format("%d correct  /  %d incorrect",
                test.getCorrectChars(), test.getIncorrectChars()));

        durationLabel.setText(AppConfig.formatClock(test.getElapsedSeconds()));
        completionHintLabel.setText(String.format("Completion: %.1f%%", test.getCompletionPercentage()));
    }

    private void populateVisualComparison() {
        String original = test.getOriginalText() != null ? test.getOriginalText()
                : (passage != null ? passage.getContent() : "");
        String typed = test.getTypedText() == null ? "" : test.getTypedText();

        originalTextFlow.getChildren().clear();
        Text origNode = new Text(original);
        origNode.getStyleClass().addAll("char-base", "char-remaining");
        origNode.setStyle("-fx-font-size: 16px;");
        originalTextFlow.getChildren().add(origNode);

        typedDiffTextFlow.getChildren().clear();
        int typedLen = typed.length();
        int origLen = original.length();

        for (int i = 0; i < typedLen; i++) {
            char actual = typed.charAt(i);
            boolean match = i < origLen && actual == original.charAt(i);
            Text node = new Text(String.valueOf(actual));
            node.getStyleClass().addAll("char-base", match ? "char-correct" : "char-incorrect");
            node.setStyle("-fx-font-size: 16px;");
            typedDiffTextFlow.getChildren().add(node);
        }

        if (typedLen < origLen) {
            Text untyped = new Text(original.substring(typedLen));
            untyped.getStyleClass().addAll("char-base", "char-remaining");
            untyped.setStyle("-fx-font-size: 16px; -fx-opacity: 0.45;");
            typedDiffTextFlow.getChildren().add(untyped);
        }
    }

    private void populateDetailedReport() {
        double minutes = test.getElapsedSeconds() / 60.0;
        formulaWpmLabel.setText(String.format(
                "Standard WPM = (Correct Chars / 5) / Minutes = (%d / 5) / %.2f min = %.2f WPM",
                test.getCorrectChars(), minutes, test.getGrossWpm()));

        formulaNetWpmLabel.setText(String.format(
                "Net WPM = max(0, ((Total Chars / 5) - Incorrect) / Minutes) = %.2f WPM",
                test.getNetWpm()));

        formulaAccuracyLabel.setText(String.format(
                "Accuracy = (Correct / Total Typed) × 100 = (%d / %d) × 100 = %.2f%%",
                test.getCorrectChars(), Math.max(1, test.getTotalChars()), test.getAccuracy()));

        TypingResult effectiveResult = resultSnapshot;
        if (effectiveResult == null && test.getOriginalText() != null) {
            effectiveResult = context.getTypingEngine().evaluate(
                    test.getOriginalText(), test.getTypedText(), test.getElapsedSeconds(), test.getDurationSeconds());
        }

        String original = test.getOriginalText() != null ? test.getOriginalText()
                : (passage != null ? passage.getContent() : "");
        String typed = test.getTypedText() == null ? "" : test.getTypedText();
        Map<String, Integer> pairCounts = new java.util.LinkedHashMap<>();
        int len = Math.min(original.length(), typed.length());
        for (int i = 0; i < len; i++) {
            char exp = original.charAt(i);
            char act = typed.charAt(i);
            if (exp != act) {
                String pair = formatChar(exp) + " -> " + formatChar(act);
                pairCounts.merge(pair, 1, Integer::sum);
            }
        }

        if (!pairCounts.isEmpty()) {
            String topMisses = pairCounts.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder()))
                    .limit(5)
                    .map(e -> e.getKey() + " (" + e.getValue() + "x)")
                    .reduce((a, b) -> a + ",  " + b)
                    .orElse("None");
            mistypedSummaryLabel.setText("Top Substitution Errors: " + topMisses);
        } else {
            mistypedSummaryLabel.setText("Top Substitution Errors: None — 100% accurate match!");
        }

        List<Recommendation> recs = context.getRecommendationService().generateForTest(test, effectiveResult);
        recommendationsContainer.getChildren().clear();
        for (Recommendation rec : recs) {
            VBox box = new VBox(4);
            box.getStyleClass().add("recommendation-card");

            HBox row = new HBox(8);
            Label title = new Label(rec.getTitle());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            Label badge = new Label(rec.getActionLabel());
            badge.getStyleClass().add("rec-badge");
            badge.getStyleClass().add(switch (rec.getLevel()) {
                case SUCCESS -> "rec-success";
                case WARNING -> "rec-warning";
                case FOCUS -> "rec-focus";
                case INFO -> "rec-info";
            });
            row.getChildren().addAll(title, spacer, badge);

            Label desc = new Label(rec.getDescription());
            desc.setWrapText(true);
            desc.getStyleClass().add("muted-label");

            box.getChildren().addAll(row, desc);
            recommendationsContainer.getChildren().add(box);
        }
    }

    private String formatChar(char c) {
        if (c == ' ') {
            return "[Space]";
        }
        return "'" + c + "'";
    }

    @FXML
    private void handleToggleDetailedReport() {
        setDetailedReportVisible(!reportExpanded);
        if (reportExpanded) {
            rootScrollPane.setVvalue(1.0);
        }
    }

    private void setDetailedReportVisible(boolean visible) {
        reportExpanded = visible;
        detailedReportPane.setVisible(visible);
        detailedReportPane.setManaged(visible);
        detailedReportBtn.setText(visible ? "Hide Detailed Report" : "View Detailed Report");
    }

    @FXML
    private void handleRetakeTest() {
        if (passage != null) {
            navigation.navigateToTypingTest(test.isPracticeMode(), passage.getCategory(), passage);
            return;
        }
        Task<Passage> task = new Task<>() {
            @Override
            protected Passage call() throws Exception {
                return context.getPassageRepository().findById(test.getPassageId()).orElse(null);
            }
        };
        task.setOnSucceeded(e -> navigation.navigateToTypingTest(
                test.isPracticeMode(), test.getPassageCategory(), task.getValue()));
        Thread worker = new Thread(task, "retake-passage-loader");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleTryAnother() {
        Task<Passage> task = new Task<>() {
            @Override
            protected Passage call() throws Exception {
                return context.getPassageRepository()
                        .findRandomByCategory(test.getPassageCategory(), test.getPassageId())
                        .orElse(null);
            }
        };
        task.setOnSucceeded(e -> navigation.navigateToTypingTest(
                test.isPracticeMode(), test.getPassageCategory(), task.getValue()));
        Thread worker = new Thread(task, "another-passage-loader");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleReturnDashboard() {
        navigation.navigateToDashboard();
    }

    @FXML
    private void handleBackHistory() {
        navigation.navigateToHistory();
    }
}
