package dev.enterpriseflow.api.security;

import java.util.Set;
import java.util.UUID;

/** The principal stored in Spring Security's context for a request carrying a valid JWT. */
public record AuthenticatedUser(UUID id, String email, Set<String> roles) {

    public boolean hasRole(String role) {
        return roles.contains(role);
    }
}
