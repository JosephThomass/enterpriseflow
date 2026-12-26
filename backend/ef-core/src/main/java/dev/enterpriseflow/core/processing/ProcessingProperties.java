package dev.enterpriseflow.core.processing;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** {@code ef.processing.*}: retry budget and backoff (RETRY-1, RETRY-2). */
@ConfigurationProperties(prefix = "ef.processing")
public record ProcessingProperties(
        @DefaultValue("5") int maxRetries,
        @DefaultValue("2s") Duration initialBackoff,
        @DefaultValue("5m") Duration maxBackoff,
        @DefaultValue("5m") Duration staleProcessingTimeout) {
}
