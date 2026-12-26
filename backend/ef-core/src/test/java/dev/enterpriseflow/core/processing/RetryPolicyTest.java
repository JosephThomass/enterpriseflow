package dev.enterpriseflow.core.processing;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class RetryPolicyTest {

    private final RetryPolicy policy = new RetryPolicy(
            new ProcessingProperties(3, Duration.ofSeconds(2), Duration.ofSeconds(30), Duration.ofMinutes(5)));

    @Test
    void delayGrowsExponentiallyWithinJitterBounds() {
        assertThat(policy.delayForAttempt(1).toMillis()).isBetween(1600L, 2400L);
        assertThat(policy.delayForAttempt(2).toMillis()).isBetween(3200L, 4800L);
        assertThat(policy.delayForAttempt(3).toMillis()).isBetween(6400L, 9600L);
    }

    @Test
    void delayIsCappedAtMaxBackoff() {
        assertThat(policy.delayForAttempt(20).toMillis()).isLessThanOrEqualTo(36_000L);
    }

    @Test
    void retryBudgetIsRespected() {
        assertThat(policy.canRetry(2)).isTrue();
        assertThat(policy.canRetry(3)).isFalse();
    }
}
