package dev.enterpriseflow.core.client;

import java.time.Instant;
import java.util.UUID;

/** API key metadata. Never includes the secret. */
public record ApiKeyView(UUID id, UUID clientId, String name, String prefix, String status, Instant createdAt,
                         Instant lastUsedAt, Instant expiresAt, Instant revokedAt) {

    public static ApiKeyView of(ApiCredentialEntity c) {
        return new ApiKeyView(c.getId(), c.getClientId(), c.getName(), c.getKeyPrefix(), c.getStatus(),
                c.getCreatedAt(), c.getLastUsedAt(), c.getExpiresAt(), c.getRevokedAt());
    }
}
