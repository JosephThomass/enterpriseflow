package dev.enterpriseflow.core.auth;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.TokenHasher;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Issues, rotates and revokes opaque refresh tokens (AUTH-2, AUTH-3, AUTH-4). */
@Service
public class RefreshTokenService {

    private final RefreshTokenRepository repository;
    private final AuthProperties properties;
    private final AuditService audit;
    private final Clock clock;

    public RefreshTokenService(RefreshTokenRepository repository, AuthProperties properties,
                               AuditService audit, Clock clock) {
        this.repository = repository;
        this.properties = properties;
        this.audit = audit;
        this.clock = clock;
    }

    public record Rotation(UUID userId, String newRawToken) {
    }

    /** Starts a new token family (one per login). Returns the raw token; only its hash is stored. */
    @Transactional
    public String issue(UUID userId) {
        return create(userId, UUID.randomUUID());
    }

    /**
     * Exchanges a valid refresh token for a new one in the same family. Presenting a token that was
     * already rotated means it was probably stolen, so the whole family is revoked.
     */
    @Transactional(noRollbackFor = AuthenticationFailedException.class)
    public Rotation rotate(String rawToken) {
        Instant now = Instant.now(clock);
        RefreshTokenEntity current = repository.findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .orElseThrow(RefreshTokenService::invalid);
        if (current.isRevoked()) {
            repository.revokeFamily(current.getFamilyId(), now);
            audit.recordUserAction(current.getUserId(), "REFRESH_TOKEN_REUSE_DETECTED", "USER",
                    current.getUserId(), "family=" + current.getFamilyId());
            throw invalid();
        }
        if (current.isExpired(now)) {
            throw invalid();
        }
        String newRaw = TokenHasher.newToken();
        RefreshTokenEntity next = repository.save(new RefreshTokenEntity(current.getUserId(),
                TokenHasher.sha256Hex(newRaw), current.getFamilyId(), now, now.plus(properties.refreshTokenTtl())));
        current.revoke(now, next.getId());
        return new Rotation(current.getUserId(), newRaw);
    }

    @Transactional
    public void revoke(String rawToken) {
        repository.findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .filter(t -> !t.isRevoked())
                .ifPresent(t -> t.revoke(Instant.now(clock), null));
    }

    @Transactional
    public void revokeAllForUser(UUID userId) {
        repository.revokeAllForUser(userId, Instant.now(clock));
    }

    private String create(UUID userId, UUID familyId) {
        Instant now = Instant.now(clock);
        String raw = TokenHasher.newToken();
        repository.save(new RefreshTokenEntity(userId, TokenHasher.sha256Hex(raw), familyId, now,
                now.plus(properties.refreshTokenTtl())));
        return raw;
    }

    private static AuthenticationFailedException invalid() {
        return new AuthenticationFailedException("INVALID_TOKEN", "Refresh token is invalid or expired");
    }
}
