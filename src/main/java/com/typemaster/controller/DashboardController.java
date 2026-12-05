package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.Recommendation;
import com.typemaster.model.TypingStatistics;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;
import com.typemaster.util.NavigationManager;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Controller for the main user dashboard populated from persisted SQLite statistics.
 */
public class DashboardController {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private Label welcomeLabel;
    @FXML private Label summarySubtitleLabel;
    @FXML private Label errorBanner;

    @FXML private Label totalTestsLabel;
    @FXML private Label avgWpmLabel;
    @FXML private Label avgTrendHintLabel;
    @FXML private Label bestWpmLabel;
    @FXML private Label avgAccuracyLabel;
    @FXML private Label totalTimeLabel;

    @FXML private LineChart<String, Number> progressChart;
    @FXML private Label emptyChartLabel;
    @FXML private VBox recommendationsBox;

    @FXML private TableView<TypingTest> recentTestsTable;
    @FXML private TableColumn<TypingTest, String> colDate;
    @FXML private TableColumn<TypingTest, String> colPassage;
    @FXML private TableColumn<TypingTest, String> colCategory;
    @FXML private TableColumn<TypingTest, String> colMode;
    @FXML private TableColumn<TypingTest, String> colWpm;
    @FXML private TableColumn<TypingTest, String> colAccuracy;
    @FXML private TableColumn<TypingTest, String> colDuration;
    @FXML private TableColumn<TypingTest, String> colRating;

    private record DashboardPayload(
            TypingStatistics stats,
            List<TypingTest> recentTests,
            List<Recommendation> recommendations,
            double trendDelta) {
    }

    public DashboardController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        User currentUser = context.getAuthenticationService().getCurrentUser();
        if (currentUser != null) {
            welcomeLabel.setText("Welcome back, " + currentUser.getDisplayName() + "!");
        }
        configureTable();
        loadDashboardData();
    }

    private void configureTable() {
        colDate.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCompletedAt() != null ? c.getValue().getCompletedAt().format(DATE_FORMAT) : "-"));
        colPassage.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassageTitle()));
        colCategory.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassageCategory()));
        colMode.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isPracticeMode() ? "Practice" : "Timed"));
        colWpm.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getGrossWpm())));
        colAccuracy.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f%%", c.getValue().getAccuracy())));
        colDuration.setCellValueFactory(c -> new SimpleStringProperty(
                AppConfig.formatDurationLabel((int) Math.round(c.getValue().getElapsedSeconds()))));
        colRating.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPerformanceRating()));

        recentTestsTable.setRowFactory(tv -> {
            TableRow<TypingTest> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    TypingTest selected = row.getItem();
                    navigation.navigateToResults(selected, null, null, true);
                }
            });
            return row;
        });
    }

    private void loadDashboardData() {
        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }

        Task<DashboardPayload> task = new Task<>() {
            @Override
            protected DashboardPayload call() throws Exception {
                TypingStatistics stats = context.getStatisticsService().getUserStatistics(user.getId());
                List<TypingTest> recent = context.getStatisticsService().getRecentTestsForUser(user.getId(), 12);
                double trend = context.getStatisticsService().calculateRecentWpmTrend(recent);
                List<Recommendation> recs = context.getRecommendationService().generateForProfile(stats, recent, trend);
                return new DashboardPayload(stats, recent, recs, trend);
            }
        };

        task.setOnSucceeded(event -> applyDashboardPayload(task.getValue()));
        task.setOnFailed(event -> {
            Throwable ex = task.getException();
            showError("Failed to load dashboard data: " + (ex != null ? ex.getMessage() : "Unknown error"));
            if (ex != null) {
                ex.printStackTrace();
            }
        });

        Thread worker = new Thread(task, "dashboard-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void applyDashboardPayload(DashboardPayload payload) {
        TypingStatistics stats = payload.stats();
        totalTestsLabel.setText(String.valueOf(stats.getTotalTests()));
        avgWpmLabel.setText(String.format("%.1f WPM", stats.getAverageWpm()));
        if (Math.abs(payload.trendDelta()) >= 0.5) {
            String sign = payload.trendDelta() > 0 ? "+" : "";
            avgTrendHintLabel.setText(String.format("%s%.1f WPM vs prior runs", sign, payload.trendDelta()));
        } else {
            avgTrendHintLabel.setText("Across all timed tests");
        }
        bestWpmLabel.setText(String.format("%.1f WPM", stats.getBestWpm()));
        avgAccuracyLabel.setText(String.format("%.1f%%", stats.getAverageAccuracy()));
        totalTimeLabel.setText(AppConfig.formatPracticeTime(stats.getTotalPracticeSeconds()));

        if (stats.getTotalTests() == 0) {
            summarySubtitleLabel.setText("No completed timed tests yet — run your first 60s test to establish a baseline.");
        } else {
            summarySubtitleLabel.setText(String.format(
                    "Across %d timed tests, your average speed is %.1f WPM with %.1f%% accuracy.",
                    stats.getTotalTests(), stats.getAverageWpm(), stats.getAverageAccuracy()));
        }

        recentTestsTable.getItems().setAll(payload.recentTests());
        populateProgressChart(payload.recentTests());
        populateRecommendations(payload.recommendations());
    }

    private void populateProgressChart(List<TypingTest> recentTests) {
        progressChart.getData().clear();
        List<TypingTest> timedNewestFirst = recentTests.stream()
                .filter(t -> !t.isPracticeMode())
                .limit(10)
                .toList();

        if (timedNewestFirst.isEmpty()) {
            progressChart.setVisible(false);
            emptyChartLabel.setVisible(true);
            emptyChartLabel.setManaged(true);
            return;
        }

        progressChart.setVisible(true);
        emptyChartLabel.setVisible(false);
        emptyChartLabel.setManaged(false);

        List<TypingTest> chronological = new ArrayList<>(timedNewestFirst);
        Collections.reverse(chronological);

        XYChart.Series<String, Number> wpmSeries = new XYChart.Series<>();
        wpmSeries.setName("Standard WPM");

        XYChart.Series<String, Number> netWpmSeries = new XYChart.Series<>();
        netWpmSeries.setName("Net WPM");

        DateTimeFormatter shortFmt = DateTimeFormatter.ofPattern("MM/dd HH:mm");
        for (int i = 0; i < chronological.size(); i++) {
            TypingTest t = chronological.get(i);
            String label = "#" + (i + 1) + " (" + t.getCompletedAt().format(shortFmt) + ")";
            wpmSeries.getData().add(new XYChart.Data<>(label, t.getGrossWpm()));
            netWpmSeries.getData().add(new XYChart.Data<>(label, t.getNetWpm()));
        }

        progressChart.getData().add(wpmSeries);
        progressChart.getData().add(netWpmSeries);
    }

    private void populateRecommendations(List<Recommendation> recommendations) {
        recommendationsBox.getChildren().clear();
        for (Recommendation rec : recommendations) {
            VBox card = new VBox(6);
            card.getStyleClass().add("recommendation-card");

            HBox topRow = new HBox(8);
            Label title = new Label(rec.getTitle());
            title.setStyle("-fx-font-weight: bold; -fx-font-size: 13px;");
            title.setWrapText(true);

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

            topRow.getChildren().addAll(title, spacer, badge);

            Label desc = new Label(rec.getDescription());
            desc.getStyleClass().add("muted-label");
            desc.setWrapText(true);

            Button actionBtn = new Button(rec.getActionLabel() + " ->");
            actionBtn.getStyleClass().add("btn-ghost");
            actionBtn.setOnAction(e -> handleRecommendationAction(rec));

            card.getChildren().addAll(topRow, desc, actionBtn);
            recommendationsBox.getChildren().add(card);
        }
    }

    private void handleRecommendationAction(Recommendation rec) {
        String label = rec.getActionLabel();
        if (label.contains("Practice")) {
            navigation.navigateToTypingTest(true, "Beginner", null);
        } else if (label.contains("Advanced")) {
            navigation.navigateToTypingTest(false, "Advanced", null);
        } else if (label.contains("Programming")) {
            navigation.navigateToTypingTest(false, "Programming", null);
        } else {
            navigation.navigateToTypingTest(false, null, null);
        }
    }

    @FXML
    private void handleQuickStartTest() {
        navigation.navigateToTypingTest(false, null, null);
    }

    @FXML
    private void handleQuickShortSprint() {
        navigation.navigateToTypingTest(false, "Beginner", null, 30, "Short");
    }

    @FXML
    private void handleQuickProgramming() {
        navigation.navigateToTypingTest(false, "Programming", null);
    }

    @FXML
    private void handlePractice() {
        navigation.navigateToTypingTest(true, "Beginner", null);
    }

    @FXML
    private void handleViewHistory() {
        navigation.navigateToHistory();
    }

    private void showError(String message) {
        errorBanner.setText(message);
        errorBanner.setVisible(true);
        errorBanner.setManaged(true);
    }
}
