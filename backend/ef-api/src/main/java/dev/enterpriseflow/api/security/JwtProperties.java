package dev.enterpriseflow.api.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings under {@code ef.jwt.*}. The secret comes from EF_JWT_SECRET (Secret Manager in GCP). */
@ConfigurationProperties(prefix = "ef.jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("enterpriseflow") String issuer,
        @DefaultValue("15m") Duration accessTokenTtl) {
}
