package dev.enterpriseflow.core.auth;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings under {@code ef.auth.*}; defaults follow docs/01-requirements.md (AUTH-2, AUTH-7, AUTH-8). */
@ConfigurationProperties(prefix = "ef.auth")
public record AuthProperties(
        @DefaultValue("5") int maxFailedLogins,
        @DefaultValue("15m") Duration lockDuration,
        @DefaultValue("7d") Duration refreshTokenTtl,
        @DefaultValue("30m") Duration passwordResetTtl) {
}
