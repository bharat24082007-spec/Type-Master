package com.typemaster.config;

import com.typemaster.database.PassageRepository;
import com.typemaster.database.TestRepository;
import com.typemaster.database.UserRepository;
import com.typemaster.service.AuthenticationService;
import com.typemaster.service.RecommendationService;
import com.typemaster.service.StatisticsService;
import com.typemaster.service.TypingEngine;

/**
 * Application-wide dependency container connecting repositories and services.
 */
public class AppContext {

    private final UserRepository userRepository;
    private final PassageRepository passageRepository;
    private final TestRepository testRepository;
    private final AuthenticationService authenticationService;
    private final TypingEngine typingEngine;
    private final StatisticsService statisticsService;
    private final RecommendationService recommendationService;

    public AppContext() {
        this.userRepository = new UserRepository();
        this.passageRepository = new PassageRepository();
        this.testRepository = new TestRepository();
        this.authenticationService = new AuthenticationService(userRepository);
        this.typingEngine = new TypingEngine();
        this.statisticsService = new StatisticsService(testRepository);
        this.recommendationService = new RecommendationService();
    }

    public UserRepository getUserRepository() {
        return userRepository;
    }

    public PassageRepository getPassageRepository() {
        return passageRepository;
    }

    public TestRepository getTestRepository() {
        return testRepository;
    }

    public AuthenticationService getAuthenticationService() {
        return authenticationService;
    }

    public TypingEngine getTypingEngine() {
        return typingEngine;
    }

    public StatisticsService getStatisticsService() {
        return statisticsService;
    }

    public RecommendationService getRecommendationService() {
        return recommendationService;
    }
}
