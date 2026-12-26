package dev.enterpriseflow.api.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Who is making the current request: a staff user (JWT) or a client system (API key).
 * Client callers are always restricted to their own client's data.
 */
public record Caller(UUID userId, UUID clientId, boolean isClient, String displayName) {

    public static Caller current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedClient c) {
            return new Caller(null, c.clientId(), true, c.clientCode());
        }
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser u) {
            return new Caller(u.id(), null, false, u.email());
        }
        throw new IllegalStateException("No authenticated caller");
    }

    /** For a client caller, its own client; for staff, the requested one (may be null = all clients). */
    public UUID scopeClientId(UUID requested) {
        return isClient ? clientId : requested;
    }
}
