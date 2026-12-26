package dev.enterpriseflow.core.auth;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * Read model of a user, built inside a transaction so lazy roles are already loaded.
 * Never contains the password hash.
 */
public record UserView(UUID id, String email, String fullName, boolean enabled, Set<String> roles,
                       Instant lockedUntil, Instant createdAt) {

    public static UserView of(UserEntity user) {
        return new UserView(user.getId(), user.getEmail(), user.getFullName(), user.isEnabled(),
                new TreeSet<>(user.getRoleNames()), user.getLockedUntil(), user.getCreatedAt());
    }
}
