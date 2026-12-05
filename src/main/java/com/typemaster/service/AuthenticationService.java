package com.typemaster.service;

import com.typemaster.database.UserRepository;
import com.typemaster.model.User;
import com.typemaster.model.UserPreferences;
import com.typemaster.util.PasswordUtil;
import com.typemaster.util.ValidationUtil;

import java.sql.SQLException;
import java.util.Optional;

/**
 * Handles user registration, authentication, profile updates, and active session state.
 */
public class AuthenticationService {

    public static class AuthException extends Exception {
        public AuthException(String message) {
            super(message);
        }

        public AuthException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private final UserRepository userRepository;
    private User currentUser;
    private UserPreferences currentPreferences;

    public AuthenticationService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public User register(String username, String displayName, String password, String confirmPassword)
            throws AuthException {
        Optional<String> usernameErr = ValidationUtil.validateUsername(username);
        if (usernameErr.isPresent()) {
            throw new AuthException(usernameErr.get());
        }
        Optional<String> displayErr = ValidationUtil.validateDisplayName(displayName);
        if (displayErr.isPresent()) {
            throw new AuthException(displayErr.get());
        }
        Optional<String> passwordErr = ValidationUtil.validatePassword(password);
        if (passwordErr.isPresent()) {
            throw new AuthException(passwordErr.get());
        }
        Optional<String> confirmErr = ValidationUtil.validatePasswordConfirmation(password, confirmPassword);
        if (confirmErr.isPresent()) {
            throw new AuthException(confirmErr.get());
        }

        String normalizedUsername = username.trim();
        try {
            if (userRepository.existsByUsername(normalizedUsername)) {
                throw new AuthException("Username '" + normalizedUsername + "' is already taken.");
            }
            String passwordHash = PasswordUtil.hashPassword(password);
            User created = userRepository.createUser(normalizedUsername, displayName.trim(), passwordHash);
            this.currentUser = created;
            this.currentPreferences = userRepository.findPreferencesByUserId(created.getId());
            return created;
        } catch (SQLException ex) {
            throw new AuthException("Database error during registration: " + ex.getMessage(), ex);
        }
    }

    public User login(String username, String password) throws AuthException {
        if (username == null || username.isBlank()) {
            throw new AuthException("Please enter your username.");
        }
        if (password == null || password.isEmpty()) {
            throw new AuthException("Please enter your password.");
        }

        try {
            User user = userRepository.findByUsername(username.trim())
                    .orElseThrow(() -> new AuthException("Invalid username or password."));

            if (!PasswordUtil.verifyPassword(password, user.getPasswordHash())) {
                throw new AuthException("Invalid username or password.");
            }

            this.currentUser = user;
            this.currentPreferences = userRepository.findPreferencesByUserId(user.getId());
            return user;
        } catch (SQLException ex) {
            throw new AuthException("Database error during login: " + ex.getMessage(), ex);
        }
    }

    public void updateDisplayName(String newDisplayName) throws AuthException {
        ensureLoggedIn();
        Optional<String> err = ValidationUtil.validateDisplayName(newDisplayName);
        if (err.isPresent()) {
            throw new AuthException(err.get());
        }
        String trimmed = newDisplayName.trim();
        try {
            userRepository.updateDisplayName(currentUser.getId(), trimmed);
            currentUser.setDisplayName(trimmed);
        } catch (SQLException ex) {
            throw new AuthException("Failed to update display name: " + ex.getMessage(), ex);
        }
    }

    public void changePassword(String currentPassword, String newPassword, String confirmPassword)
            throws AuthException {
        ensureLoggedIn();
        if (currentPassword == null || currentPassword.isEmpty()) {
            throw new AuthException("Please enter your current password.");
        }
        if (!PasswordUtil.verifyPassword(currentPassword, currentUser.getPasswordHash())) {
            throw new AuthException("Current password is incorrect.");
        }
        Optional<String> passErr = ValidationUtil.validatePassword(newPassword);
        if (passErr.isPresent()) {
            throw new AuthException(passErr.get());
        }
        Optional<String> confirmErr = ValidationUtil.validatePasswordConfirmation(newPassword, confirmPassword);
        if (confirmErr.isPresent()) {
            throw new AuthException(confirmErr.get());
        }
        if (currentPassword.equals(newPassword)) {
            throw new AuthException("New password must be different from your current password.");
        }

        String newHash = PasswordUtil.hashPassword(newPassword);
        try {
            userRepository.updatePasswordHash(currentUser.getId(), newHash);
            currentUser.setPasswordHash(newHash);
        } catch (SQLException ex) {
            throw new AuthException("Failed to update password: " + ex.getMessage(), ex);
        }
    }

    public void savePreferences(UserPreferences preferences) throws AuthException {
        ensureLoggedIn();
        try {
            preferences.setUserId(currentUser.getId());
            userRepository.savePreferences(preferences);
            this.currentPreferences = preferences;
        } catch (SQLException ex) {
            throw new AuthException("Failed to save preferences: " + ex.getMessage(), ex);
        }
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public UserPreferences getCurrentPreferences() {
        if (currentPreferences == null && currentUser != null) {
            currentPreferences = new UserPreferences(currentUser.getId());
        }
        return currentPreferences;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public void logout() {
        this.currentUser = null;
        this.currentPreferences = null;
    }

    private void ensureLoggedIn() throws AuthException {
        if (currentUser == null) {
            throw new AuthException("No active user session.");
        }
    }
}
