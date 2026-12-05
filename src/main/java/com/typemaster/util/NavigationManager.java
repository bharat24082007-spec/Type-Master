package com.typemaster.util;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.controller.DashboardController;
import com.typemaster.controller.HistoryController;
import com.typemaster.controller.LoginController;
import com.typemaster.controller.MainShellController;
import com.typemaster.controller.ProfileController;
import com.typemaster.controller.RegisterController;
import com.typemaster.controller.ResultsController;
import com.typemaster.controller.TypingTestController;
import com.typemaster.model.Passage;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingTest;
import com.typemaster.model.UserPreferences;
import javafx.animation.FadeTransition;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.io.IOException;
import java.net.URL;
import java.util.List;
import java.util.Objects;

/**
 * Coordinates screen navigation, FXML loading, theme switching, and smooth transitions.
 */
public class NavigationManager {

    public enum Screen {
        DASHBOARD,
        TYPING_TEST,
        PRACTICE,
        RESULTS,
        HISTORY,
        PROFILE
    }

    private final Stage primaryStage;
    private final AppContext context;
    private Scene scene;
    private MainShellController shellController;
    private String activeTheme = AppConfig.THEME_DARK;
    private Screen currentScreen;
    private Runnable activeNavigationGuard;

    public NavigationManager(Stage primaryStage, AppContext context) {
        this.primaryStage = primaryStage;
        this.context = context;
    }

    public AppContext getContext() {
        return context;
    }

    public Stage getPrimaryStage() {
        return primaryStage;
    }

    public String getActiveTheme() {
        return activeTheme;
    }

    public void setActiveNavigationGuard(Runnable guard) {
        this.activeNavigationGuard = guard;
    }

    public void clearNavigationGuard() {
        this.activeNavigationGuard = null;
    }

    public void showLogin() {
        context.getAuthenticationService().logout();
        shellController = null;
        clearNavigationGuard();
        loadRootScene("/fxml/login.fxml", new LoginController(this, context));
    }

    public void showRegister() {
        shellController = null;
        clearNavigationGuard();
        loadRootScene("/fxml/register.fxml", new RegisterController(this, context));
    }

    public void enterAuthenticatedShell() {
        UserPreferences prefs = context.getAuthenticationService().getCurrentPreferences();
        if (prefs != null && prefs.getTheme() != null) {
            activeTheme = prefs.getTheme();
        }
        MainShellController shell = new MainShellController(this, context);
        this.shellController = shell;
        loadRootScene("/fxml/main-shell.fxml", shell);
        navigateToDashboard();
    }

    public void navigateToDashboard() {
        if (!runGuardIfPresent()) {
            return;
        }
        currentScreen = Screen.DASHBOARD;
        loadIntoShell("/fxml/dashboard.fxml", new DashboardController(this, context), Screen.DASHBOARD, "Dashboard");
    }

    public void navigateToTypingTest(boolean practiceMode, String preferredCategory, Passage preferredPassage) {
        navigateToTypingTest(practiceMode, preferredCategory, preferredPassage, null, null);
    }

    public void navigateToTypingTest(
            boolean practiceMode,
            String preferredCategory,
            Passage preferredPassage,
            Integer preferredDuration,
            String preferredLength) {
        if (!runGuardIfPresent()) {
            return;
        }
        Screen screen = practiceMode ? Screen.PRACTICE : Screen.TYPING_TEST;
        currentScreen = screen;
        TypingTestController controller = new TypingTestController(
                this, context, practiceMode, preferredCategory, preferredPassage, preferredDuration, preferredLength);
        String title = practiceMode ? "Practice Mode" : "Typing Speed Test";
        loadIntoShell("/fxml/typing-test.fxml", controller, screen, title);
    }

    public void navigateToResults(TypingTest test, TypingResult resultSnapshot, Passage passage, boolean fromHistory) {
        clearNavigationGuard();
        currentScreen = Screen.RESULTS;
        ResultsController controller = new ResultsController(this, context, test, resultSnapshot, passage, fromHistory);
        loadIntoShell("/fxml/results.fxml", controller, Screen.RESULTS, "Performance Results");
    }

    public void navigateToHistory() {
        if (!runGuardIfPresent()) {
            return;
        }
        currentScreen = Screen.HISTORY;
        loadIntoShell("/fxml/history.fxml", new HistoryController(this, context), Screen.HISTORY, "History & Analytics");
    }

    public void navigateToProfile() {
        if (!runGuardIfPresent()) {
            return;
        }
        currentScreen = Screen.PROFILE;
        loadIntoShell("/fxml/profile.fxml", new ProfileController(this, context), Screen.PROFILE, "User Profile");
    }

    public void toggleTheme() {
        String nextTheme = AppConfig.THEME_DARK.equals(activeTheme)
                ? AppConfig.THEME_LIGHT
                : AppConfig.THEME_DARK;
        setTheme(nextTheme);
        if (context.getAuthenticationService().isLoggedIn()) {
            UserPreferences prefs = context.getAuthenticationService().getCurrentPreferences();
            prefs.setTheme(nextTheme);
            try {
                context.getAuthenticationService().savePreferences(prefs);
            } catch (Exception ignored) {
                // Theme still updates visually even if preference persistence fails transiently.
            }
        }
    }

    public void setTheme(String theme) {
        this.activeTheme = AppConfig.THEME_LIGHT.equalsIgnoreCase(theme)
                ? AppConfig.THEME_LIGHT
                : AppConfig.THEME_DARK;
        if (scene != null && scene.getRoot() != null) {
            applyThemeClasses(scene.getRoot());
        }
        if (shellController != null) {
            shellController.updateThemeToggleLabel(this.activeTheme);
        }
    }

    private boolean runGuardIfPresent() {
        if (activeNavigationGuard != null) {
            activeNavigationGuard.run();
            activeNavigationGuard = null;
        }
        return true;
    }

    private void loadRootScene(String fxmlPath, Object controller) {
        try {
            FXMLLoader loader = new FXMLLoader(resolveResource(fxmlPath));
            loader.setController(controller);
            Parent root = loader.load();
            applyThemeClasses(root);

            if (scene == null) {
                scene = new Scene(root, AppConfig.WINDOW_DEFAULT_WIDTH, AppConfig.WINDOW_DEFAULT_HEIGHT);
                attachStylesheets(scene);
                primaryStage.setScene(scene);
            } else {
                scene.setRoot(root);
            }
            playFadeIn(root);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load FXML view: " + fxmlPath, ex);
        }
    }

    private void loadIntoShell(String fxmlPath, Object controller, Screen screen, String headerTitle) {
        if (shellController == null) {
            enterAuthenticatedShell();
            return;
        }
        try {
            FXMLLoader loader = new FXMLLoader(resolveResource(fxmlPath));
            loader.setController(controller);
            Parent content = loader.load();
            shellController.setContent(content, screen, headerTitle);
            playFadeIn(content);
        } catch (IOException ex) {
            throw new IllegalStateException("Failed to load shell content: " + fxmlPath, ex);
        }
    }

    private void attachStylesheets(Scene targetScene) {
        List<String> cssFiles = List.of(
                "/css/main.css",
                "/css/dashboard.css",
                "/css/typing-test.css",
                "/css/components.css"
        );
        for (String css : cssFiles) {
            targetScene.getStylesheets().add(resolveResource(css).toExternalForm());
        }
    }

    private void applyThemeClasses(Parent root) {
        root.getStyleClass().removeAll("theme-dark", "theme-light");
        if (AppConfig.THEME_LIGHT.equals(activeTheme)) {
            root.getStyleClass().add("theme-light");
        } else {
            root.getStyleClass().add("theme-dark");
        }
    }

    private void playFadeIn(Parent node) {
        node.setOpacity(0.0);
        FadeTransition ft = new FadeTransition(Duration.millis(160), node);
        ft.setFromValue(0.0);
        ft.setToValue(1.0);
        ft.play();
    }

    private URL resolveResource(String path) {
        return Objects.requireNonNull(getClass().getResource(path), "Missing resource: " + path);
    }

    public Screen getCurrentScreen() {
        return currentScreen;
    }
}
