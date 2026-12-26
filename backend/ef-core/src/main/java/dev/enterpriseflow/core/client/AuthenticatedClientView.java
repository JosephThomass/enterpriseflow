package dev.enterpriseflow.core.client;

import java.util.Set;
import java.util.UUID;

/** Result of a successful API key check: who is calling and what they may do. */
public record AuthenticatedClientView(UUID clientId, UUID credentialId, String clientCode,
                                      Set<ClientPermission> permissions, int rateLimitPerMinute) {
}
