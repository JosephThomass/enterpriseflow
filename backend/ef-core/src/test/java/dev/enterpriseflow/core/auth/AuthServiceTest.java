package dev.enterpriseflow.core.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.enterpriseflow.core.audit.AuditService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final AuditService audit = mock(AuditService.class);
    private final AuthProperties props = new AuthProperties(3, Duration.ofMinutes(15), Duration.ofDays(7), Duration.ofMinutes(30));
    private AuthService service;
    private UserEntity user;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, encoder, props, audit, Clock.fixed(NOW, ZoneOffset.UTC));
        user = new UserEntity("joseph@example.com", "hash", "Joseph");
        when(users.findByEmailIgnoreCase("joseph@example.com")).thenReturn(Optional.of(user));
    }

    @Test
    void validCredentialsReturnUserAndResetFailures() {
        when(encoder.matches("right", "hash")).thenReturn(true);

        UserView view = service.authenticate("  Joseph@Example.com ", "right");

        assertThat(view.email()).isEqualTo("joseph@example.com");
        assertThat(user.getFailedLoginCount()).isZero();
    }

    @Test
    void unknownEmailFailsWithGenericMessage() {
        when(users.findByEmailIgnoreCase("nobody@example.com")).thenReturn(Optional.empty());
        when(encoder.matches(anyString(), anyString())).thenReturn(false);

        assertThatThrownBy(() -> service.authenticate("nobody@example.com", "x"))
                .isInstanceOf(AuthenticationFailedException.class)
                .extracting("code").isEqualTo("INVALID_CREDENTIALS");
    }

    @Test
    void accountLocksAfterMaxFailedAttempts() {
        when(encoder.matches(any(), any())).thenReturn(false);

        for (int i = 0; i < 3; i++) {
            assertThatThrownBy(() -> service.authenticate("joseph@example.com", "wrong"))
                    .extracting("code").isEqualTo("INVALID_CREDENTIALS");
        }

        assertThat(user.isLocked(NOW)).isTrue();
        assertThat(user.getLockedUntil()).isEqualTo(NOW.plus(Duration.ofMinutes(15)));
        assertThatThrownBy(() -> service.authenticate("joseph@example.com", "right"))
                .extracting("code").isEqualTo("ACCOUNT_LOCKED");
    }

    @Test
    void disabledAccountCannotLogIn() {
        user.setEnabled(false);

        assertThatThrownBy(() -> service.authenticate("joseph@example.com", "right"))
                .extracting("code").isEqualTo("ACCOUNT_DISABLED");
    }
}
