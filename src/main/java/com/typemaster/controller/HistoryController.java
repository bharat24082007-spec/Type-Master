package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.database.TestRepository;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;
import com.typemaster.util.NavigationManager;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.chart.AreaChart;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.stage.FileChooser;

import java.io.BufferedWriter;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Controller for the History & Analytics screen with JavaFX trend charts and test inspection.
 */
public class HistoryController {

    private static final String ALL_CATEGORIES = "All Categories";
    private static final String MODE_ALL = "All Sessions";
    private static final String MODE_TIMED = "Timed Tests";
    private static final String MODE_PRACTICE = "Practice Only";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private Label summaryCountLabel;
    @FXML private Label errorBanner;
    @FXML private ComboBox<String> categoryFilterCombo;
    @FXML private ComboBox<String> modeFilterCombo;
    @FXML private Button exportCsvButton;
    @FXML private Button inspectButton;

    @FXML private LineChart<String, Number> wpmTrendChart;
    @FXML private AreaChart<String, Number> accuracyTrendChart;
    @FXML private NumberAxis accuracyYAxis;
    @FXML private BarChart<String, Number> categoryComparisonChart;
    @FXML private Label emptyWpmChartLabel;
    @FXML private Label emptyAccChartLabel;
    @FXML private Label emptyCategoryChartLabel;

    @FXML private TableView<TypingTest> historyTable;
    @FXML private TableColumn<TypingTest, String> colDate;
    @FXML private TableColumn<TypingTest, String> colPassage;
    @FXML private TableColumn<TypingTest, String> colCategory;
    @FXML private TableColumn<TypingTest, String> colMode;
    @FXML private TableColumn<TypingTest, String> colWpm;
    @FXML private TableColumn<TypingTest, String> colNetWpm;
    @FXML private TableColumn<TypingTest, String> colAccuracy;
    @FXML private TableColumn<TypingTest, String> colDuration;
    @FXML private TableColumn<TypingTest, String> colRating;

    private List<TypingTest> allTests = List.of();
    private List<TypingTest> filteredTests = List.of();
    private List<TestRepository.CategorySummary> categorySummaries = List.of();

    private record HistoryPayload(
            List<TypingTest> tests,
            List<TestRepository.CategorySummary> categorySummaries) {
    }

    public HistoryController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        setupFilters();
        setupTable();
        loadHistoryData();
    }

    private void setupFilters() {
        List<String> categories = new ArrayList<>();
        categories.add(ALL_CATEGORIES);
        categories.addAll(AppConfig.PASSAGE_CATEGORIES);
        categoryFilterCombo.getItems().setAll(categories);
        categoryFilterCombo.setValue(ALL_CATEGORIES);

        modeFilterCombo.getItems().setAll(MODE_ALL, MODE_TIMED, MODE_PRACTICE);
        modeFilterCombo.setValue(MODE_ALL);

        categoryFilterCombo.valueProperty().addListener((obs, o, n) -> applyFilters());
        modeFilterCombo.valueProperty().addListener((obs, o, n) -> applyFilters());
    }

    private void setupTable() {
        colDate.setCellValueFactory(c -> new SimpleStringProperty(
                c.getValue().getCompletedAt() != null ? c.getValue().getCompletedAt().format(DATE_FORMAT) : "-"));
        colPassage.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassageTitle()));
        colCategory.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPassageCategory()));
        colMode.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isPracticeMode() ? "Practice" : "Timed"));
        colWpm.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getGrossWpm())));
        colNetWpm.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f", c.getValue().getNetWpm())));
        colAccuracy.setCellValueFactory(c -> new SimpleStringProperty(String.format("%.1f%%", c.getValue().getAccuracy())));
        colDuration.setCellValueFactory(c -> new SimpleStringProperty(
                AppConfig.formatDurationLabel((int) Math.round(c.getValue().getElapsedSeconds()))));
        colRating.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPerformanceRating()));

        historyTable.getSelectionModel().selectedItemProperty().addListener((obs, oldSel, newSel) ->
                inspectButton.setDisable(newSel == null));

        historyTable.setRowFactory(tv -> {
            TableRow<TypingTest> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (event.getClickCount() == 2 && !row.isEmpty()) {
                    navigation.navigateToResults(row.getItem(), null, null, true);
                }
            });
            return row;
        });
    }

    private void loadHistoryData() {
        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }

        Task<HistoryPayload> task = new Task<>() {
            @Override
            protected HistoryPayload call() throws Exception {
                List<TypingTest> tests = context.getStatisticsService().getAllTestsForUser(user.getId());
                List<TestRepository.CategorySummary> summaries = context.getStatisticsService().getCategorySummaries(user.getId());
                return new HistoryPayload(tests, summaries);
            }
        };

        task.setOnSucceeded(e -> {
            HistoryPayload payload = task.getValue();
            this.allTests = payload.tests();
            this.categorySummaries = payload.categorySummaries();
            populateCategoryComparisonChart();
            applyFilters();
        });

        task.setOnFailed(e -> {
            Throwable ex = task.getException();
            showError("Failed to load test history: " + (ex != null ? ex.getMessage() : "Unknown error"));
            if (ex != null) {
                ex.printStackTrace();
            }
        });

        Thread worker = new Thread(task, "history-data-loader");
        worker.setDaemon(true);
        worker.start();
    }

    private void applyFilters() {
        String selectedCat = categoryFilterCombo.getValue();
        String selectedMode = modeFilterCombo.getValue();

        List<TypingTest> filtered = allTests.stream()
                .filter(t -> ALL_CATEGORIES.equals(selectedCat) || selectedCat == null
                        || selectedCat.equalsIgnoreCase(t.getPassageCategory()))
                .filter(t -> {
                    if (MODE_TIMED.equals(selectedMode)) {
                        return !t.isPracticeMode();
                    }
                    if (MODE_PRACTICE.equals(selectedMode)) {
                        return t.isPracticeMode();
                    }
                    return true;
                })
                .toList();

        this.filteredTests = filtered;
        historyTable.getItems().setAll(filtered);
        exportCsvButton.setDisable(filtered.isEmpty());
        summaryCountLabel.setText(String.format("Showing %d of %d recorded sessions", filtered.size(), allTests.size()));
        populateTimeSeriesCharts(filtered);
    }

    private void populateTimeSeriesCharts(List<TypingTest> filteredNewestFirst) {
        wpmTrendChart.getData().clear();
        accuracyTrendChart.getData().clear();

        boolean empty = filteredNewestFirst.isEmpty();
        wpmTrendChart.setVisible(!empty);
        accuracyTrendChart.setVisible(!empty);
        emptyWpmChartLabel.setVisible(empty);
        emptyWpmChartLabel.setManaged(empty);
        emptyAccChartLabel.setVisible(empty);
        emptyAccChartLabel.setManaged(empty);

        if (empty) {
            return;
        }

        List<TypingTest> chronological = new ArrayList<>(filteredNewestFirst.stream().limit(25).toList());
        Collections.reverse(chronological);

        double minAcc = chronological.stream().mapToDouble(TypingTest::getAccuracy).min().orElse(0.0);
        double lower = Math.max(0.0, Math.floor((minAcc - 5.0) / 10.0) * 10.0);
        if (lower >= 100.0) {
            lower = 80.0;
        }
        accuracyYAxis.setLowerBound(lower);
        accuracyYAxis.setUpperBound(100.0);
        accuracyYAxis.setTickUnit(Math.max(5.0, (100.0 - lower) / 5.0));

        XYChart.Series<String, Number> wpmSeries = new XYChart.Series<>();
        wpmSeries.setName("Standard WPM");

        XYChart.Series<String, Number> netWpmSeries = new XYChart.Series<>();
        netWpmSeries.setName("Net WPM");

        XYChart.Series<String, Number> accSeries = new XYChart.Series<>();
        accSeries.setName("Accuracy %");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("MM/dd HH:mm");
        for (int i = 0; i < chronological.size(); i++) {
            TypingTest t = chronological.get(i);
            String label = "#" + (i + 1) + " " + t.getCompletedAt().format(fmt);
            wpmSeries.getData().add(new XYChart.Data<>(label, t.getGrossWpm()));
            netWpmSeries.getData().add(new XYChart.Data<>(label, t.getNetWpm()));
            accSeries.getData().add(new XYChart.Data<>(label, t.getAccuracy()));
        }

        wpmTrendChart.getData().add(wpmSeries);
        wpmTrendChart.getData().add(netWpmSeries);
        accuracyTrendChart.getData().add(accSeries);
    }

    private void populateCategoryComparisonChart() {
        categoryComparisonChart.getData().clear();
        boolean empty = categorySummaries.isEmpty();
        categoryComparisonChart.setVisible(!empty);
        emptyCategoryChartLabel.setVisible(empty);
        emptyCategoryChartLabel.setManaged(empty);
        if (empty) {
            return;
        }

        XYChart.Series<String, Number> avgSeries = new XYChart.Series<>();
        avgSeries.setName("Average WPM");

        XYChart.Series<String, Number> bestSeries = new XYChart.Series<>();
        bestSeries.setName("Best WPM");

        for (TestRepository.CategorySummary summary : categorySummaries) {
            avgSeries.getData().add(new XYChart.Data<>(summary.category(), summary.averageWpm()));
            bestSeries.getData().add(new XYChart.Data<>(summary.category(), summary.bestWpm()));
        }

        categoryComparisonChart.getData().add(avgSeries);
        categoryComparisonChart.getData().add(bestSeries);
    }

    @FXML
    private void handleExportCsv() {
        if (filteredTests.isEmpty()) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Typing History as CSV");
        chooser.setInitialFileName("typemaster-history.csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Files (*.csv)", "*.csv"));
        File file = chooser.showSaveDialog(navigation.getPrimaryStage());
        if (file == null) {
            return;
        }
        try (BufferedWriter writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write("Date,Passage,Category,Mode,WPM,NetWPM,AccuracyPct,ErrorPct,TotalChars,CorrectChars,IncorrectChars,ElapsedSeconds,Rating");
            writer.newLine();
            for (TypingTest t : filteredTests) {
                writer.write(String.format("\"%s\",\"%s\",\"%s\",%s,%.2f,%.2f,%.2f,%.2f,%d,%d,%d,%.2f,%s",
                        t.getCompletedAt() != null ? t.getCompletedAt().format(DATE_FORMAT) : "",
                        t.getPassageTitle().replace("\"", "\"\""),
                        t.getPassageCategory().replace("\"", "\"\""),
                        t.isPracticeMode() ? "Practice" : "Timed",
                        t.getGrossWpm(),
                        t.getNetWpm(),
                        t.getAccuracy(),
                        t.getErrorPercentage(),
                        t.getTotalChars(),
                        t.getCorrectChars(),
                        t.getIncorrectChars(),
                        t.getElapsedSeconds(),
                        t.getPerformanceRating()));
                writer.newLine();
            }
        } catch (Exception ex) {
            showError("Failed to export CSV: " + ex.getMessage());
        }
    }

    @FXML
    private void handleInspectSelected() {
        TypingTest selected = historyTable.getSelectionModel().getSelectedItem();
        if (selected != null) {
            navigation.navigateToResults(selected, null, null, true);
        }
    }

    private void showError(String message) {
        errorBanner.setText(message);
        errorBanner.setVisible(true);
        errorBanner.setManaged(true);
    }
}
