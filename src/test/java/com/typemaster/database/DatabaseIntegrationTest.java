package com.typemaster.database;

import com.typemaster.config.AppConfig;
import com.typemaster.model.Passage;
import com.typemaster.model.TypingResult;
import com.typemaster.model.TypingStatistics;
import com.typemaster.model.TypingTest;
import com.typemaster.model.User;
import com.typemaster.model.UserPreferences;
import com.typemaster.service.AuthenticationService;
import com.typemaster.service.RecommendationService;
import com.typemaster.service.StatisticsService;
import com.typemaster.service.TypingEngine;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseIntegrationTest {

    @TempDir
    Path tempDir;

    private UserRepository userRepository;
    private PassageRepository passageRepository;
    private TestRepository testRepository;
    private AuthenticationService authService;
    private StatisticsService statisticsService;
    private TypingEngine typingEngine;

    @BeforeEach
    void setUp() throws Exception {
        Path dbFile = tempDir.resolve("test-typemaster.db");
        System.setProperty("typemaster.db.path", dbFile.toString());
        DatabaseInitializer.initialize();

        userRepository = new UserRepository();
        passageRepository = new PassageRepository();
        testRepository = new TestRepository();
        authService = new AuthenticationService(userRepository);
        statisticsService = new StatisticsService(testRepository);
        typingEngine = new TypingEngine();
    }

    @AfterEach
    void tearDown() {
        System.clearProperty("typemaster.db.path");
    }

    @Test
    void databaseSeedsAllCategoriesAndPersistsUserAndTestLifecycle() throws Exception {
        for (String category : AppConfig.PASSAGE_CATEGORIES) {
            List<Passage> byCat = passageRepository.findByCategory(category);
            assertFalse(byCat.isEmpty(), "Expected seeded passages for category " + category);
            assertFalse(passageRepository.findByCategoryAndLength(category, "Short").isEmpty(),
                    "Expected Short passages for category " + category);
            assertFalse(passageRepository.findByCategoryAndLength(category, "Medium").isEmpty(),
                    "Expected Medium passages for category " + category);
            assertFalse(passageRepository.findByCategoryAndLength(category, "Long").isEmpty(),
                    "Expected Long passages for category " + category);
        }
        // Re-running initialize should remain idempotent
        int beforeCount = passageRepository.findAll().size();
        DatabaseInitializer.initialize();
        assertEquals(beforeCount, passageRepository.findAll().size());

        User registered = authService.register("bharat_dev", "Bharat", "Pass1234", "Pass1234");
        assertTrue(registered.getId() > 0);

        // Duplicate username rejected
        assertThrows(AuthenticationService.AuthException.class,
                () -> authService.register("BHARAT_DEV", "Duplicate", "Pass1234", "Pass1234"));

        // Logout & Login with stored hash
        authService.logout();
        assertFalse(authService.isLoggedIn());
        User loggedIn = authService.login("bharat_dev", "Pass1234");
        assertEquals("Bharat", loggedIn.getDisplayName());

        // Preferences persistence
        UserPreferences prefs = authService.getCurrentPreferences();
        prefs.setTheme(AppConfig.THEME_LIGHT);
        prefs.setDefaultDuration(120);
        authService.savePreferences(prefs);
        assertEquals(AppConfig.THEME_LIGHT, userRepository.findPreferencesByUserId(loggedIn.getId()).getTheme());

        // Save two timed tests and verify aggregated statistics
        Passage passage = passageRepository.findByCategory("Intermediate").get(0);
        String target = passage.getContent();
        String typed1 = target.substring(0, Math.min(100, target.length()));
        TypingResult res1 = typingEngine.evaluate(target, typed1, 30.0, 30);
        TypingTest test1 = typingEngine.buildTypingTest(loggedIn, passage, typed1, res1, false);
        statisticsService.saveCompletedTest(test1);

        String typed2 = target.substring(0, Math.min(150, target.length()));
        TypingResult res2 = typingEngine.evaluate(target, typed2, 30.0, 30);
        TypingTest test2 = typingEngine.buildTypingTest(loggedIn, passage, typed2, res2, false);
        statisticsService.saveCompletedTest(test2);

        TypingStatistics stats = statisticsService.getUserStatistics(loggedIn.getId());
        assertEquals(2, stats.getTotalTests());
        assertEquals(res2.getWpm(), stats.getBestWpm(), 0.05);
        assertEquals(60.0, stats.getTotalPracticeSeconds(), 0.05);
        assertEquals(100.0, stats.getAverageAccuracy(), 0.05);

        List<TypingTest> history = statisticsService.getAllTestsForUser(loggedIn.getId());
        assertEquals(2, history.size());
        assertNotNull(history.get(0).getOriginalText());

        RecommendationService recService = new RecommendationService();
        assertFalse(recService.generateForProfile(stats, history, 0.0).isEmpty());
    }
}
