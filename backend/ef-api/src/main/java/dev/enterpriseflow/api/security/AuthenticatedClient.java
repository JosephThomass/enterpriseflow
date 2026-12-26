package dev.enterpriseflow.api.security;

import java.util.Set;
import java.util.UUID;

/** The principal for a request authenticated with an X-API-Key header. */
public record AuthenticatedClient(UUID clientId, UUID credentialId, String clientCode, Set<String> permissions) {
}
