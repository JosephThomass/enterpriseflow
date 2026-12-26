package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.common.InvalidRequestException;

/** Minimum password rules: 8–72 characters (BCrypt ignores bytes past 72), at least one letter and one digit. */
public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    public static void check(String rawPassword, String field) {
        if (rawPassword == null || rawPassword.length() < 8 || rawPassword.length() > 72
                || rawPassword.chars().noneMatch(Character::isLetter)
                || rawPassword.chars().noneMatch(Character::isDigit)) {
            throw new InvalidRequestException("WEAK_PASSWORD",
                    "Password must be 8-72 characters and contain at least one letter and one digit", field);
        }
    }
}
