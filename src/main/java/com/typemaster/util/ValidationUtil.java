package com.typemaster.util;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Input validation helpers for authentication and profile forms.
 */
public final class ValidationUtil {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z0-9_.-]{3,24}$");

    private ValidationUtil() {
    }

    public static Optional<String> validateUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.of("Username is required.");
        }
        String trimmed = username.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            return Optional.of("Username must be 3-24 characters (letters, numbers, '.', '-', '_').");
        }
        return Optional.empty();
    }

    public static Optional<String> validateDisplayName(String displayName) {
        if (displayName == null || displayName.isBlank()) {
            return Optional.of("Display name is required.");
        }
        String trimmed = displayName.trim();
        if (trimmed.length() < 2 || trimmed.length() > 40) {
            return Optional.of("Display name must be between 2 and 40 characters.");
        }
        return Optional.empty();
    }

    public static Optional<String> validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            return Optional.of("Password is required.");
        }
        if (password.length() < 6) {
            return Optional.of("Password must be at least 6 characters long.");
        }
        if (password.length() > 128) {
            return Optional.of("Password must not exceed 128 characters.");
        }
        boolean hasLetter = password.chars().anyMatch(Character::isLetter);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);
        if (!hasLetter || !hasDigit) {
            return Optional.of("Password must contain at least one letter and one number.");
        }
        return Optional.empty();
    }

    public static Optional<String> validatePasswordConfirmation(String password, String confirmPassword) {
        if (confirmPassword == null || confirmPassword.isEmpty()) {
            return Optional.of("Please confirm your password.");
        }
        if (!confirmPassword.equals(password)) {
            return Optional.of("Passwords do not match.");
        }
        return Optional.empty();
    }
}
