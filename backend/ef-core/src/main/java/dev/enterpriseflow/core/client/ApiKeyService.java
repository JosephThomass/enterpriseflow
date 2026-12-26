package dev.enterpriseflow.core.client;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.TokenHasher;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues, lists, revokes, regenerates and verifies API keys (CLIENT-2, SEC-2). */
@Service
public class ApiKeyService {

    public static final String KEY_PREFIX = "ef_live_";
    private static final String ALPHABET = "abcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final ApiCredentialRepository credentials;
    private final BusinessClientRepository clients;
    private final AuditService audit;
    private final Clock clock;

    public ApiKeyService(ApiCredentialRepository credentials, BusinessClientRepository clients,
                         AuditService audit, Clock clock) {
        this.credentials = credentials;
        this.clients = clients;
        this.audit = audit;
        this.clock = clock;
    }

    /** The only time the full key is ever returned. */
    public record IssuedKey(ApiKeyView key, String apiKey) {
    }

    @Transactional
    public IssuedKey issue(UUID actorId, UUID clientId, String name, Instant expiresAt) {
        BusinessClientEntity client = clients.findById(clientId)
                .filter(BusinessClientEntity::isActive)
                .orElseThrow(() -> new NotFoundException("Active client", clientId));
        String prefix = randomPrefix();
        String secret = TokenHasher.newToken();
        ApiCredentialEntity credential = credentials.save(new ApiCredentialEntity(client.getId(), prefix,
                TokenHasher.sha256Hex(secret), name.trim(), actorId, Instant.now(clock), expiresAt));
        audit.recordUserAction(actorId, "API_KEY_CREATED", "API_KEY", credential.getId(),
                "client=" + client.getCode() + " prefix=" + prefix);
        return new IssuedKey(ApiKeyView.of(credential), KEY_PREFIX + prefix + "_" + secret);
    }

    @Transactional(readOnly = true)
    public List<ApiKeyView> list(UUID clientId) {
        return credentials.findByClientIdOrderByCreatedAtDesc(clientId).stream().map(ApiKeyView::of).toList();
    }

    @Transactional
    public void revoke(UUID actorId, UUID keyId) {
        ApiCredentialEntity credential = find(keyId);
        if (credential.isUsable(Instant.now(clock))) {
            credential.revoke(Instant.now(clock));
            audit.recordUserAction(actorId, "API_KEY_REVOKED", "API_KEY", keyId, "prefix=" + credential.getKeyPrefix());
        }
    }

    /** Revokes the key and issues a replacement with the same name and expiry. */
    @Transactional
    public IssuedKey regenerate(UUID actorId, UUID keyId) {
        ApiCredentialEntity old = find(keyId);
        old.revoke(Instant.now(clock));
        audit.recordUserAction(actorId, "API_KEY_REGENERATED", "API_KEY", keyId, "prefix=" + old.getKeyPrefix());
        return issue(actorId, old.getClientId(), old.getName(), old.getExpiresAt());
    }

    /**
     * Verifies a raw key in O(1): split off the prefix, look up the row, compare the secret's hash in
     * constant time. Returns empty for any invalid, revoked, expired or suspended-client key.
     */
    @Transactional(readOnly = true)
    public Optional<AuthenticatedClientView> authenticate(String rawKey) {
        if (rawKey == null || !rawKey.startsWith(KEY_PREFIX)) {
            return Optional.empty();
        }
        String rest = rawKey.substring(KEY_PREFIX.length());
        int sep = rest.indexOf('_');
        if (sep <= 0 || sep == rest.length() - 1) {
            return Optional.empty();
        }
        String prefix = rest.substring(0, sep);
        String secret = rest.substring(sep + 1);
        Instant now = Instant.now(clock);
        return credentials.findByKeyPrefix(prefix)
                .filter(c -> c.isUsable(now))
                .filter(c -> MessageDigest.isEqual(
                        c.getKeyHash().getBytes(StandardCharsets.UTF_8),
                        TokenHasher.sha256Hex(secret).getBytes(StandardCharsets.UTF_8)))
                .flatMap(c -> clients.findById(c.getClientId())
                        .filter(BusinessClientEntity::isActive)
                        .map(client -> new AuthenticatedClientView(client.getId(), c.getId(), client.getCode(),
                                client.getPermissions().isEmpty() ? EnumSet.noneOf(ClientPermission.class)
                                        : EnumSet.copyOf(client.getPermissions()),
                                client.getRateLimitPerMinute())));
    }

    @Transactional
    public void markUsed(UUID credentialId) {
        credentials.touch(credentialId, Instant.now(clock));
    }

    private ApiCredentialEntity find(UUID keyId) {
        return credentials.findById(keyId).orElseThrow(() -> new NotFoundException("API key", keyId));
    }

    private static String randomPrefix() {
        StringBuilder sb = new StringBuilder(10);
        for (int i = 0; i < 10; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
