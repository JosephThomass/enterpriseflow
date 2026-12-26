package dev.enterpriseflow.core.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.TokenHasher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RefreshTokenServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    private final RefreshTokenRepository repo = mock(RefreshTokenRepository.class);
    private final AuthProperties props = new AuthProperties(5, Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofMinutes(30));
    private RefreshTokenService service;
    private final UUID userId = UUID.randomUUID();
    private final UUID familyId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        service = new RefreshTokenService(repo, props, mock(AuditService.class), Clock.fixed(NOW, ZoneOffset.UTC));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void rotationRevokesOldTokenAndReturnsNewOneInSameFamily() {
        RefreshTokenEntity current = token("raw-1", NOW.plus(Duration.ofDays(1)));

        RefreshTokenService.Rotation rotation = service.rotate("raw-1");

        assertThat(rotation.userId()).isEqualTo(userId);
        assertThat(rotation.newRawToken()).isNotEqualTo("raw-1");
        assertThat(current.isRevoked()).isTrue();
    }

    @Test
    void reusingARotatedTokenRevokesTheWholeFamily() {
        RefreshTokenEntity current = token("raw-1", NOW.plus(Duration.ofDays(1)));
        current.revoke(NOW.minusSeconds(60), UUID.randomUUID());

        assertThatThrownBy(() -> service.rotate("raw-1"))
                .isInstanceOf(AuthenticationFailedException.class)
                .extracting("code").isEqualTo("INVALID_TOKEN");
        verify(repo).revokeFamily(eq(familyId), eq(NOW));
    }

    @Test
    void expiredTokenIsRejected() {
        token("raw-1", NOW.minusSeconds(1));

        assertThatThrownBy(() -> service.rotate("raw-1")).extracting("code").isEqualTo("INVALID_TOKEN");
    }

    @Test
    void unknownTokenIsRejected() {
        when(repo.findByTokenHash(any())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.rotate("nope")).extracting("code").isEqualTo("INVALID_TOKEN");
    }

    private RefreshTokenEntity token(String raw, Instant expiresAt) {
        RefreshTokenEntity entity = new RefreshTokenEntity(userId, TokenHasher.sha256Hex(raw), familyId,
                NOW.minus(Duration.ofHours(1)), expiresAt);
        when(repo.findByTokenHash(TokenHasher.sha256Hex(raw))).thenReturn(Optional.of(entity));
        return entity;
    }
}
