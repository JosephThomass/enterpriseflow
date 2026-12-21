package dev.enterpriseflow.core.transaction;

import static dev.enterpriseflow.core.transaction.TransactionStatus.*;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class TransactionStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertThat(PENDING.canTransitionTo(PROCESSING)).isTrue();
        assertThat(PROCESSING.canTransitionTo(SUCCESSFUL)).isTrue();
    }

    @Test
    void retryPathIsAllowed() {
        assertThat(PROCESSING.canTransitionTo(RETRY_SCHEDULED)).isTrue();
        assertThat(RETRY_SCHEDULED.canTransitionTo(PROCESSING)).isTrue();
        assertThat(RETRY_SCHEDULED.canTransitionTo(DEAD_LETTER)).isTrue();
    }

    @Test
    void successfulIsFinalAndCannotBeReprocessed() {
        assertThat(SUCCESSFUL.allowedTransitions()).isEmpty();
        assertThat(SUCCESSFUL.isManuallyRetryable()).isFalse();
    }

    @Test
    void pendingCannotSkipProcessing() {
        assertThat(PENDING.canTransitionTo(SUCCESSFUL)).isFalse();
        assertThat(PENDING.canTransitionTo(FAILED)).isFalse();
    }

    @ParameterizedTest
    @EnumSource(value = TransactionStatus.class, names = {"FAILED", "DEAD_LETTER"})
    void failedAndDeadLetterCanBeManuallyRetried(TransactionStatus status) {
        assertThat(status.isManuallyRetryable()).isTrue();
        assertThat(status.canTransitionTo(PENDING)).isTrue();
    }

    @ParameterizedTest
    @EnumSource(TransactionStatus.class)
    void noStatusTransitionsToItself(TransactionStatus status) {
        assertThat(status.canTransitionTo(status)).isFalse();
    }
}
