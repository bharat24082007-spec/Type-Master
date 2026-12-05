package com.typemaster.ui;

import com.typemaster.config.AppContext;
import com.typemaster.database.DatabaseInitializer;
import com.typemaster.model.Passage;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;
import com.typemaster.util.NavigationManager;
import javafx.application.Platform;
import javafx.stage.Stage;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class FxScreensSmokeTest {

    @TempDir(cleanup = CleanupMode.ON_SUCCESS)
    static Path tempDir;

    private static boolean toolkitStarted = false;

    @BeforeAll
    static void startJavaFx() throws Exception {
        Path dbFile = tempDir.resolve("fx-smoke.db");
        System.setProperty("typemaster.db.path", dbFile.toString());
        DatabaseInitializer.initialize();

        CompletableFuture<Void> ready = new CompletableFuture<>();
        try {
            Platform.startup(() -> {
                toolkitStarted = true;
                ready.complete(null);
            });
        } catch (IllegalStateException alreadyRunning) {
            toolkitStarted = true;
            ready.complete(null);
        }
        ready.get(10, TimeUnit.SECONDS);
    }

    @AfterAll
    static void cleanup() {
        System.clearProperty("typemaster.db.path");
    }

    @Test
    void allFxmlScreensAndControllersLoadAndNavigateCleanly() throws Exception {
        assertTrue(toolkitStarted);

        CompletableFuture<Void> outcome = new CompletableFuture<>();
        Platform.runLater(() -> {
            try {
                AppContext context = new AppContext();
                Stage stage = new Stage();
                NavigationManager nav = new NavigationManager(stage, context);

                nav.showLogin();
                assertNotNull(stage.getScene());

                nav.showRegister();
                assertNotNull(stage.getScene().getRoot());

                User user = context.getAuthenticationService().register(
                        "smoke_user", "Smoke User", "Test1234", "Test1234");
                Passage passage = context.getPassageRepository().findByCategory("Intermediate").get(0);
                String sample = passage.getContent().substring(0, Math.min(40, passage.getContent().length()));
                TypingResult result = context.getTypingEngine().evaluate(passage.getContent(), sample, 20.0, 60);
                TypingTest savedTest = context.getStatisticsService().saveCompletedTest(
                        context.getTypingEngine().buildTypingTest(user, passage, sample, result, false));

                nav.enterAuthenticatedShell();
                nav.navigateToDashboard();
                nav.navigateToTypingTest(false, "Intermediate", passage);
                nav.navigateToTypingTest(false, "Beginner", null, 30, "Short");
                nav.navigateToTypingTest(true, "Beginner", null);
                nav.navigateToResults(savedTest, result, passage, false);
                nav.navigateToHistory();
                nav.navigateToProfile();
                nav.toggleTheme();
                nav.toggleTheme();

                stage.close();
                outcome.complete(null);
            } catch (Throwable ex) {
                outcome.completeExceptionally(ex);
            }
        });

        outcome.get(15, TimeUnit.SECONDS);
        // Allow daemon loader threads launched by controllers to finish before TempDir cleanup
        Thread.sleep(600);
    }
}
