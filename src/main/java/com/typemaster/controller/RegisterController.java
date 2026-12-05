package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.User;
import com.typemaster.service.AuthenticationService;
import com.typemaster.util.NavigationManager;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;

/**
 * Controller for the user registration screen.
 */
public class RegisterController {

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private TextField usernameField;
    @FXML private TextField displayNameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField visiblePasswordField;
    @FXML private PasswordField confirmPasswordField;
    @FXML private TextField visibleConfirmPasswordField;
    @FXML private Button togglePasswordButton;
    @FXML private Button registerButton;
    @FXML private Button themeButton;
    @FXML private Label errorLabel;
    @FXML private Label strengthLabel;

    private boolean passwordVisible = false;

    public RegisterController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        visibleConfirmPasswordField.textProperty().bindBidirectional(confirmPasswordField.textProperty());
        passwordField.textProperty().addListener((obs, o, newVal) -> updatePasswordStrength(newVal));
        updateThemeButtonText();
    }

    private void updatePasswordStrength(String pwd) {
        strengthLabel.getStyleClass().removeAll("strength-weak", "strength-fair", "strength-strong");
        if (pwd == null || pwd.isEmpty()) {
            strengthLabel.setText("");
            return;
        }
        boolean hasLetter = pwd.chars().anyMatch(Character::isLetter);
        boolean hasDigit = pwd.chars().anyMatch(Character::isDigit);
        boolean hasSpecial = pwd.chars().anyMatch(c -> !Character.isLetterOrDigit(c));
        if (pwd.length() >= 10 && hasLetter && hasDigit && hasSpecial) {
            strengthLabel.setText("Strength: Strong");
            strengthLabel.getStyleClass().add("strength-strong");
        } else if (pwd.length() >= 6 && hasLetter && hasDigit) {
            strengthLabel.setText("Strength: Fair");
            strengthLabel.getStyleClass().add("strength-fair");
        } else {
            strengthLabel.setText("Strength: Weak");
            strengthLabel.getStyleClass().add("strength-weak");
        }
    }

    @FXML
    private void handleTogglePassword() {
        passwordVisible = !passwordVisible;
        visiblePasswordField.setVisible(passwordVisible);
        visiblePasswordField.setManaged(passwordVisible);
        passwordField.setVisible(!passwordVisible);
        passwordField.setManaged(!passwordVisible);

        visibleConfirmPasswordField.setVisible(passwordVisible);
        visibleConfirmPasswordField.setManaged(passwordVisible);
        confirmPasswordField.setVisible(!passwordVisible);
        confirmPasswordField.setManaged(!passwordVisible);

        togglePasswordButton.setText(passwordVisible ? "Hide" : "Show");
    }

    @FXML
    private void handleToggleTheme() {
        navigation.toggleTheme();
        updateThemeButtonText();
    }

    @FXML
    private void handleRegister() {
        hideError();
        String username = usernameField.getText();
        String displayName = displayNameField.getText();
        String password = passwordField.getText();
        String confirmPassword = confirmPasswordField.getText();

        setLoading(true);
        Task<User> registerTask = new Task<>() {
            @Override
            protected User call() throws Exception {
                return context.getAuthenticationService().register(username, displayName, password, confirmPassword);
            }
        };

        registerTask.setOnSucceeded(event -> {
            setLoading(false);
            navigation.enterAuthenticatedShell();
        });

        registerTask.setOnFailed(event -> {
            setLoading(false);
            Throwable ex = registerTask.getException();
            if (ex instanceof AuthenticationService.AuthException) {
                showError(ex.getMessage());
            } else {
                showError("Registration failed due to an unexpected error.");
                if (ex != null) {
                    ex.printStackTrace();
                }
            }
        });

        Thread worker = new Thread(registerTask, "auth-register-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleGoToLogin() {
        navigation.showLogin();
    }

    private void setLoading(boolean loading) {
        registerButton.setDisable(loading);
        registerButton.setText(loading ? "Creating Account..." : "Create Account");
    }

    private void showError(String message) {
        errorLabel.setText(message);
        errorLabel.setVisible(true);
        errorLabel.setManaged(true);
    }

    private void hideError() {
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);
    }

    private void updateThemeButtonText() {
        themeButton.setText(AppConfig.THEME_DARK.equals(navigation.getActiveTheme()) ? "Light Mode" : "Dark Mode");
    }
}
