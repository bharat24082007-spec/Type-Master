package com.typemaster;

import com.typemaster.config.AppConfig;
import com.typemaster.config.AppContext;
import com.typemaster.database.DatabaseInitializer;
import com.typemaster.util.NavigationManager;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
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
        primaryStage.getIcons().add(createAppIcon());
        primaryStage.setOnCloseRequest(event -> Platform.exit());

        navigation.showLogin();
        primaryStage.show();
    }

    private Image createAppIcon() {
        Canvas canvas = new Canvas(64, 64);
        GraphicsContext gc = canvas.getGraphicsContext2D();
        gc.setFill(Color.web("#18191D"));
        gc.fillRoundRect(2, 2, 60, 60, 16, 16);
        gc.setStroke(Color.web("#F59E0B"));
        gc.setLineWidth(3);
        gc.strokeRoundRect(3.5, 3.5, 57, 57, 14, 14);
        gc.setFill(Color.web("#F59E0B"));
        gc.setFont(Font.font("Consolas", FontWeight.BOLD, 34));
        gc.fillText("T", 22, 44);
        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.TRANSPARENT);
        return canvas.snapshot(params, null);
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
