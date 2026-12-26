package dev.enterpriseflow.api.security;

import dev.enterpriseflow.core.auth.UserView;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;

/** Creates and verifies short-lived HS256 access tokens. */
@Service
public class JwtService {

    private final SecretKey key;
    private final JwtProperties properties;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock) {
        if (properties.secret() == null || properties.secret().getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException(
                    "ef.jwt.secret (EF_JWT_SECRET) must be set and at least 32 bytes long");
        }
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.properties = properties;
        this.clock = clock;
    }

    public String createAccessToken(UserView user) {
        Instant now = Instant.now(clock);
        return Jwts.builder()
                .subject(user.id().toString())
                .issuer(properties.issuer())
                .claim("email", user.email())
                .claim("roles", List.copyOf(user.roles()))
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.accessTokenTtl())))
                .signWith(key)
                .compact();
    }

    public long accessTokenTtlSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }

    /** @throws JwtException if the token is malformed, tampered with or expired. */
    public AuthenticatedUser parse(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .requireIssuer(properties.issuer())
                .clock(() -> Date.from(Instant.now(clock)))
                .build()
                .parseSignedClaims(token)
                .getPayload();
        Set<String> roles = new LinkedHashSet<>();
        Object raw = claims.get("roles");
        if (raw instanceof List<?> list) {
            list.forEach(r -> roles.add(String.valueOf(r)));
        }
        return new AuthenticatedUser(UUID.fromString(claims.getSubject()), claims.get("email", String.class), roles);
    }
}
