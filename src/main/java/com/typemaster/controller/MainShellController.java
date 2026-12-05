package com.typemaster.controller;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.model.User;
import com.typemaster.util.NavigationManager;
import com.typemaster.util.NavigationManager.Screen;
import javafx.fxml.FXML;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

import java.util.EnumMap;
import java.util.Map;

/**
 * Controller for the authenticated application shell (sidebar navigation, header, and content host).
 */
public class MainShellController {

    private final NavigationManager navigation;
    private final AppContext context;

    @FXML private Button navDashboard;
    @FXML private Button navTypingTest;
    @FXML private Button navPractice;
    @FXML private Button navHistory;
    @FXML private Button navProfile;

    @FXML private Label avatarLabel;
    @FXML private Label sidebarNameLabel;
    @FXML private Label sidebarUsernameLabel;
    @FXML private Button themeToggleButton;
    @FXML private Label headerTitleLabel;
    @FXML private Label headerSubtitleLabel;
    @FXML private StackPane contentHost;

    private final Map<Screen, Button> navButtons = new EnumMap<>(Screen.class);

    public MainShellController(NavigationManager navigation, AppContext context) {
        this.navigation = navigation;
        this.context = context;
    }

    @FXML
    public void initialize() {
        navButtons.put(Screen.DASHBOARD, navDashboard);
        navButtons.put(Screen.TYPING_TEST, navTypingTest);
        navButtons.put(Screen.PRACTICE, navPractice);
        navButtons.put(Screen.HISTORY, navHistory);
        navButtons.put(Screen.PROFILE, navProfile);

        refreshUserBadge();
        updateThemeToggleLabel(navigation.getActiveTheme());
    }

    public void refreshUserBadge() {
        User user = context.getAuthenticationService().getCurrentUser();
        if (user == null) {
            return;
        }
        String displayName = user.getDisplayName();
        sidebarNameLabel.setText(displayName);
        sidebarUsernameLabel.setText("@" + user.getUsername());
        String initial = (displayName != null && !displayName.isBlank())
                ? displayName.substring(0, 1).toUpperCase()
                : "U";
        avatarLabel.setText(initial);
    }

    public void setContent(Parent content, Screen activeScreen, String title) {
        refreshUserBadge();
        contentHost.getChildren().setAll(content);
        headerTitleLabel.setText(title);
        headerSubtitleLabel.setText(switch (activeScreen) {
            case DASHBOARD -> "Overview of your typing performance and progress";
            case TYPING_TEST -> "Timed speed evaluation with anti-manipulation timer";
            case PRACTICE -> "Untimed deliberate practice for rhythm and accuracy";
            case RESULTS -> "Detailed test report and character-level comparison";
            case HISTORY -> "Historical test records and improvement charts";
            case PROFILE -> "Manage your account, display name, password, and preferences";
        });

        for (Button btn : navButtons.values()) {
            btn.getStyleClass().remove("nav-button-active");
        }
        Button activeBtn = navButtons.get(activeScreen);
        if (activeBtn != null && !activeBtn.getStyleClass().contains("nav-button-active")) {
            activeBtn.getStyleClass().add("nav-button-active");
        }
    }

    public void updateThemeToggleLabel(String theme) {
        if (themeToggleButton != null) {
            themeToggleButton.setText(AppConfig.THEME_DARK.equals(theme) ? "Light" : "Dark");
        }
    }

    @FXML
    private void handleNavDashboard() {
        navigation.navigateToDashboard();
    }

    @FXML
    private void handleNavTypingTest() {
        navigation.navigateToTypingTest(false, null, null);
    }

    @FXML
    private void handleNavPractice() {
        navigation.navigateToTypingTest(true, "Beginner", null);
    }

    @FXML
    private void handleNavHistory() {
        navigation.navigateToHistory();
    }

    @FXML
    private void handleNavProfile() {
        navigation.navigateToProfile();
    }

    @FXML
    private void handleToggleTheme() {
        navigation.toggleTheme();
    }

    @FXML
    private void handleLogout() {
        navigation.showLogin();
    }
}
