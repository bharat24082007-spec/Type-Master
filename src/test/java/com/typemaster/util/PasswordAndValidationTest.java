package com.typemaster.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PasswordAndValidationTest {

    @Test
    void passwordHashingUsesUniqueSaltsAndVerifiesCorrectly() {
        String raw = "TypeMaster2026";
        String hash1 = PasswordUtil.hashPassword(raw);
        String hash2 = PasswordUtil.hashPassword(raw);

        assertNotEquals(raw, hash1);
        assertNotEquals(hash1, hash2);
        assertTrue(PasswordUtil.verifyPassword(raw, hash1));
        assertTrue(PasswordUtil.verifyPassword(raw, hash2));
        assertFalse(PasswordUtil.verifyPassword("WrongPass1", hash1));
        assertFalse(PasswordUtil.verifyPassword("", hash1));
        assertFalse(PasswordUtil.verifyPassword(raw, "malformed"));
    }

    @Test
    void validationRulesRejectInvalidAndAcceptValidInputs() {
        assertTrue(ValidationUtil.validateUsername("ab").isPresent());
        assertTrue(ValidationUtil.validateUsername("bad user!").isPresent());
        assertTrue(ValidationUtil.validateUsername("valid_user.1").isEmpty());

        assertTrue(ValidationUtil.validatePassword("12345").isPresent());
        assertTrue(ValidationUtil.validatePassword("onlyletters").isPresent());
        assertTrue(ValidationUtil.validatePassword("123456").isPresent());
        assertTrue(ValidationUtil.validatePassword("Secure123").isEmpty());

        assertTrue(ValidationUtil.validatePasswordConfirmation("Secure123", "Other123").isPresent());
        assertTrue(ValidationUtil.validatePasswordConfirmation("Secure123", "Secure123").isEmpty());
    }
}
