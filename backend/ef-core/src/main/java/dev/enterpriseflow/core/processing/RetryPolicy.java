package dev.enterpriseflow.core.processing;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.stereotype.Component;

/** Exponential backoff with ±20% jitter: 2s, 4s, 8s … capped at maxBackoff. */
@Component
public class RetryPolicy {

    private final ProcessingProperties properties;

    public RetryPolicy(ProcessingProperties properties) {
        this.properties = properties;
    }

    public boolean canRetry(int retriesSoFar) {
        return retriesSoFar < properties.maxRetries();
    }

    public Duration delayForAttempt(int attempt) {
        long base = properties.initialBackoff().toMillis();
        long exp = base * (1L << Math.min(Math.max(attempt - 1, 0), 20));
        long capped = Math.min(exp, properties.maxBackoff().toMillis());
        double jitter = 0.8 + ThreadLocalRandom.current().nextDouble() * 0.4;
        return Duration.ofMillis((long) (capped * jitter));
    }
}
