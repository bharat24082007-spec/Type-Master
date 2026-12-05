package com.typemaster;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.database.DatabaseInitializer;
import com.typemaster.util.NavigationManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.stage.Stage;

/**
 * JavaFX application entry point for TypeMaster.
 */
public class Main extends Application {

    @Override
    public void start(Stage primaryStage) {
        try {
            DatabaseInitializer.initialize();
        } catch (Exception ex) {
            showStartupError("Database Initialization Failed",
                    "TypeMaster could not initialize the local SQLite database:\n" + ex.getMessage());
            Platform.exit();
            return;
        }

        AppContext context = new AppContext();
        NavigationManager navigation = new NavigationManager(primaryStage, context);

        primaryStage.setTitle(AppConfig.APP_NAME + " - " + AppConfig.APP_SUBTITLE);
        primaryStage.setMinWidth(AppConfig.WINDOW_MIN_WIDTH);
        primaryStage.setMinHeight(AppConfig.WINDOW_MIN_HEIGHT);
        primaryStage.setOnCloseRequest(event -> Platform.exit());

        navigation.showLogin();
        primaryStage.show();
    }

    private void showStartupError(String title, String content) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.setContentText(content);
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
