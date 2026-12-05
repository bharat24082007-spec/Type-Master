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
 * Controller for the Welcome / Login screen.
 */
public class LoginController {

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private TextField visiblePasswordField;
    @FXML private Button togglePasswordButton;
    @FXML private Button loginButton;
    @FXML private Button themeButton;
    @FXML private Label errorLabel;

    private boolean passwordVisible = false;

    public LoginController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        visiblePasswordField.textProperty().bindBidirectional(passwordField.textProperty());
        updateThemeButtonText();
    }

    @FXML
    private void handleTogglePassword() {
        passwordVisible = !passwordVisible;
        visiblePasswordField.setVisible(passwordVisible);
        visiblePasswordField.setManaged(passwordVisible);
        passwordField.setVisible(!passwordVisible);
        passwordField.setManaged(!passwordVisible);
        togglePasswordButton.setText(passwordVisible ? "Hide" : "Show");
    }

    @FXML
    private void handleToggleTheme() {
        navigation.toggleTheme();
        updateThemeButtonText();
    }

    @FXML
    private void handleLogin() {
        hideError();
        String username = usernameField.getText();
        String password = passwordField.getText();

        if (username == null || username.isBlank()) {
            showError("Please enter your username.");
            usernameField.requestFocus();
            return;
        }
        if (password == null || password.isEmpty()) {
            showError("Please enter your password.");
            (passwordVisible ? visiblePasswordField : passwordField).requestFocus();
            return;
        }

        setLoading(true);
        Task<User> loginTask = new Task<>() {
            @Override
            protected User call() throws Exception {
                return context.getAuthenticationService().login(username, password);
            }
        };

        loginTask.setOnSucceeded(event -> {
            setLoading(false);
            navigation.enterAuthenticatedShell();
        });

        loginTask.setOnFailed(event -> {
            setLoading(false);
            Throwable ex = loginTask.getException();
            if (ex instanceof AuthenticationService.AuthException) {
                showError(ex.getMessage());
            } else {
                showError("Unable to sign in right now. Please try again.");
                if (ex != null) {
                    ex.printStackTrace();
                }
            }
        });

        Thread worker = new Thread(loginTask, "auth-login-worker");
        worker.setDaemon(true);
        worker.start();
    }

    @FXML
    private void handleGoToRegister() {
        navigation.showRegister();
    }

    private void setLoading(boolean loading) {
        loginButton.setDisable(loading);
        loginButton.setText(loading ? "Signing In..." : "Sign In");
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
