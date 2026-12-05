package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.TypingStatistics;
import com.typemaster.model.User;
import com.typemaster.model.UserPreferences;
import com.typemaster.service.AuthenticationService;
import com.typemaster.util.NavigationManager;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.util.StringConverter;

import java.time.format.DateTimeFormatter;

/**
 * Controller for the User Profile, Password Update, and Preferences screen.
 */
public class ProfileController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("MMMM dd, yyyy");

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private Label profileAvatarLabel;
    @FXML private Label profileDisplayNameLabel;
    @FXML private Label profileUsernameLabel;
    @FXML private Label memberSinceLabel;
    @FXML private Label feedbackBanner;

    @FXML private Label totalTestsLabel;
    @FXML private Label bestWpmLabel;
    @FXML private Label avgWpmLabel;
    @FXML private Label avgAccuracyLabel;

    @FXML private TextField usernameReadOnlyField;
    @FXML private TextField displayNameField;
    @FXML private Button saveNameButton;

    @FXML private ComboBox<String> themeCombo;
    @FXML private ComboBox<Integer> defaultDurationCombo;
    @FXML private ComboBox<String> defaultCategoryCombo;
    @FXML private Button savePrefsButton;

    @FXML private PasswordField currentPasswordField;
    @FXML private TextField visibleCurrentPasswordField;
    @FXML private PasswordField newPasswordField;
    @FXML private TextField visibleNewPasswordField;
    @FXML private PasswordField confirmNewPasswordField;
    @FXML private TextField visibleConfirmPasswordField;
    @FXML private Button togglePasswordButton;
    @FXML private Button changePasswordButton;

    private boolean passwordsVisible = false;

    public ProfileController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        visibleCurrentPasswordField.textProperty().bindBidirectional(currentPasswordField.textProperty());
        visibleNewPasswordField.textProperty().bindBidirectional(newPasswordField.textProperty());
        visibleConfirmPasswordField.textProperty().bindBidirectional(confirmNewPasswordField.textProperty());
        populateUserHeader();
        setupPreferenceControls();
        loadStats();
    }

    @FXML
    private void handleTogglePasswords() {
        passwordsVisible = !passwordsVisible;
        toggleFieldPair(currentPasswordField, visibleCurrentPasswordField, passwordsVisible);
        toggleFieldPair(newPasswordField, visibleNewPasswordField, passwordsVisible);
        toggleFieldPair(confirmNewPasswordField, visibleConfirmPasswordField, passwordsVisible);
        togglePasswordButton.setText(passwordsVisible ? "Hide Passwords" : "Show Passwords");
    }

    private void toggleFieldPair(PasswordField hidden, TextField visible, boolean show) {
        visible.setVisible(show);
        visible.setManaged(show);
        hidden.setVisible(!show);
        hidden.setManaged(!show);
    }

    private void populateUserHeader() {
        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }
        profileDisplayNameLabel.setText(user.getDisplayName());
        profileUsernameLabel.setText("@" + user.getUsername());
        profileAvatarLabel.setText(user.getDisplayName().substring(0, 1).toUpperCase());
        memberSinceLabel.setText("Account created: " +
                (user.getCreatedAt() != null ? user.getCreatedAt().format(DATE_FMT) : "--"));
        usernameReadOnlyField.setText(user.getUsername());
        displayNameField.setText(user.getDisplayName());
    }

    private void setupPreferenceControls() {
        themeCombo.getItems().setAll(AppConfig.THEME_DARK, AppConfig.THEME_LIGHT);
        defaultDurationCombo.getItems().setAll(AppConfig.TEST_DURATIONS_SECONDS);
        defaultDurationCombo.setConverter(new StringConverter<>() {
            @Override
            public String toString(Integer sec) {
                return sec == null ? "" : AppConfig.formatDurationLabel(sec);
            }

            @Override
            public Integer fromString(String s) {
                return 60;
            }
        });
        defaultCategoryCombo.getItems().setAll(AppConfig.PASSAGE_CATEGORIES);

        UserPreferences prefs = context.getAuthenticationService().getCurrentPreferences();
        if (prefs != null) {
            themeCombo.setValue(prefs.getTheme());
            defaultDurationCombo.setValue(prefs.getDefaultDuration());
            defaultCategoryCombo.setValue(prefs.getDefaultCategory());
        }
    }

    private void loadStats() {
        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }
        Task<TypingStatistics> task = new Task<>() {
            @Override
            protected TypingStatistics call() throws Exception {
                return context.getStatisticsService().getUserStatistics(user.getId());
            }
        };
        task.setOnSucceeded(e -> {
            TypingStatistics stats = task.getValue();
            totalTestsLabel.setText(String.valueOf(stats.getTotalTests()));
            bestWpmLabel.setText(String.format("%.1f WPM", stats.getBestWpm()));
            avgWpmLabel.setText(String.format("%.1f WPM", stats.getAverageWpm()));
            avgAccuracyLabel.setText(String.format("%.1f%%", stats.getAverageAccuracy()));
        });
        task.setOnFailed(e -> showFeedback("Could not load profile statistics.", true));
        Thread worker = new Thread(task, "profile-stats-loader");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleUpdateDisplayName() {
        hideFeedback();
        String newName = displayNameField.getText();
        saveNameButton.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                context.getAuthenticationService().updateDisplayName(newName);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            saveNameButton.setDisable(false);
            populateUserHeader();
            showFeedback("Display name updated successfully.", false);
        });
        task.setOnFailed(e -> {
            saveNameButton.setDisable(false);
            Throwable ex = task.getException();
            showFeedback(ex != null ? ex.getMessage() : "Failed to update display name.", true);
        });
        Thread worker = new Thread(task, "update-name-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleSavePreferences() {
        hideFeedback();
        UserPreferences prefs = context.getAuthenticationService().getCurrentPreferences();
        prefs.setTheme(themeCombo.getValue());
        prefs.setDefaultDuration(defaultDurationCombo.getValue());
        prefs.setDefaultCategory(defaultCategoryCombo.getValue());

        savePrefsButton.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                context.getAuthenticationService().savePreferences(prefs);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            savePrefsButton.setDisable(false);
            navigation.setTheme(prefs.getTheme());
            showFeedback("Preferences saved.", false);
        });
        task.setOnFailed(e -> {
            savePrefsButton.setDisable(false);
            Throwable ex = task.getException();
            showFeedback(ex != null ? ex.getMessage() : "Failed to save preferences.", true);
        });
        Thread worker = new Thread(task, "save-prefs-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleChangePassword() {
        hideFeedback();
        String curr = currentPasswordField.getText();
        String next = newPasswordField.getText();
        String conf = confirmNewPasswordField.getText();

        changePasswordButton.setDisable(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                context.getAuthenticationService().changePassword(curr, next, conf);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            changePasswordButton.setDisable(false);
            currentPasswordField.clear();
            newPasswordField.clear();
            confirmNewPasswordField.clear();
            showFeedback("Password changed successfully.", false);
        });
        task.setOnFailed(e -> {
            changePasswordButton.setDisable(false);
            Throwable ex = task.getException();
            if (ex instanceof AuthenticationService.AuthException) {
                showFeedback(ex.getMessage(), true);
            } else {
                showFeedback("Failed to change password: " + (ex != null ? ex.getMessage() : "Unknown error"), true);
            }
        });
        Thread worker = new Thread(task, "change-password-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void showFeedback(String message, boolean isError) {
        feedbackBanner.getStyleClass().removeAll("error-banner", "success-banner");
        feedbackBanner.getStyleClass().add(isError ? "error-banner" : "success-banner");
        feedbackBanner.setText(message);
        feedbackBanner.setVisible(true);
        feedbackBanner.setManaged(true);
    }

    private void hideFeedback() {
        feedbackBanner.setVisible(false);
        feedbackBanner.setManaged(false);
    }
}
