package dev.enterpriseflow.core.transaction;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Lifecycle of an invoice processing transaction.
 *
 * <p>Allowed transitions are declared here once so that services, the worker and the
 * database-level guarded updates all agree on the same state machine.
 */
public enum TransactionStatus {
    PENDING,
    PROCESSING,
    SUCCESSFUL,
    FAILED,
    RETRY_SCHEDULED,
    DEAD_LETTER;

    private Set<TransactionStatus> next;

    static {
        PENDING.next = EnumSet.of(PROCESSING);
        PROCESSING.next = EnumSet.of(SUCCESSFUL, FAILED, RETRY_SCHEDULED, DEAD_LETTER);
        RETRY_SCHEDULED.next = EnumSet.of(PROCESSING, DEAD_LETTER);
        // Manual retry / DLQ reprocess puts a finished transaction back in the queue.
        FAILED.next = EnumSet.of(PENDING);
        DEAD_LETTER.next = EnumSet.of(PENDING);
        SUCCESSFUL.next = EnumSet.noneOf(TransactionStatus.class);
    }

    public boolean canTransitionTo(TransactionStatus target) {
        return next.contains(target);
    }

    public Set<TransactionStatus> allowedTransitions() {
        return Collections.unmodifiableSet(next);
    }

    public boolean isTerminal() {
        return this == SUCCESSFUL || this == FAILED || this == DEAD_LETTER;
    }

    /** Statuses from which a manual retry may be requested (RETRY-3). */
    public boolean isManuallyRetryable() {
        return this == FAILED || this == DEAD_LETTER;
    }
}
