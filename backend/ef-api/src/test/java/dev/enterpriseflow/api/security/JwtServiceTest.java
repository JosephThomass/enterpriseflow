package dev.enterpriseflow.api.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.enterpriseflow.core.auth.UserView;
import io.jsonwebtoken.JwtException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {

    private static final String SECRET = "test-secret-that-is-at-least-32-bytes-long";
    private static final Instant NOW = Instant.parse("2026-12-24T10:00:00Z");

    private final UserView user = new UserView(UUID.randomUUID(), "joseph@example.com", "Joseph", true,
            Set.of("ADMIN", "DEVELOPER"), null, NOW);

    private JwtService at(Instant instant) {
        return new JwtService(new JwtProperties(SECRET, "enterpriseflow", Duration.ofMinutes(15)),
                Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void tokenRoundTripKeepsIdEmailAndRoles() {
        JwtService jwt = at(NOW);

        AuthenticatedUser parsed = jwt.parse(jwt.createAccessToken(user));

        assertThat(parsed.id()).isEqualTo(user.id());
        assertThat(parsed.email()).isEqualTo("joseph@example.com");
        assertThat(parsed.roles()).containsExactlyInAnyOrder("ADMIN", "DEVELOPER");
    }

    @Test
    void expiredTokenIsRejected() {
        String token = at(NOW).createAccessToken(user);

        assertThatThrownBy(() -> at(NOW.plus(Duration.ofMinutes(16))).parse(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tamperedTokenIsRejected() {
        JwtService jwt = at(NOW);
        String token = jwt.createAccessToken(user);
        String tampered = token.substring(0, token.length() - 2) + (token.endsWith("A") ? "BB" : "AA");

        assertThatThrownBy(() -> jwt.parse(tampered)).isInstanceOf(JwtException.class);
    }

    @Test
    void shortSecretIsRefusedAtStartup() {
        assertThatThrownBy(() -> new JwtService(new JwtProperties("too-short", "enterpriseflow", Duration.ofMinutes(15)),
                Clock.systemUTC())).isInstanceOf(IllegalStateException.class);
    }
}
