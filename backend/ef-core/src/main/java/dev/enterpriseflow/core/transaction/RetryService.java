package dev.enterpriseflow.core.transaction;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.outbox.OutboxService;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Manual retry and dead-letter reprocessing (RETRY-3, RETRY-5). The invoice is never re-created:
 * the same transaction goes back to PENDING and a new outbox event is written, so a retry cannot
 * produce a duplicate invoice (RETRY-6).
 */
@Service
public class RetryService {

    private final TransactionRepository transactions;
    private final TransactionEventRepository events;
    private final RetryAttemptRepository retries;
    private final OutboxService outbox;
    private final AuditService audit;
    private final TransactionTemplate perItemTx;
    private final Clock clock;

    public RetryService(TransactionRepository transactions, TransactionEventRepository events,
                        RetryAttemptRepository retries, OutboxService outbox, AuditService audit,
                        PlatformTransactionManager txManager, Clock clock) {
        this.transactions = transactions;
        this.events = events;
        this.retries = retries;
        this.outbox = outbox;
        this.audit = audit;
        this.perItemTx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    public record ReprocessResult(List<UUID> queued, List<String> skipped) {
    }

    @Transactional
    public void retry(UUID actorId, String actorName, UUID transactionId) {
        requeue(actorId, actorName, transactionId, RetryAttemptEntity.MANUAL);
    }

    public ReprocessResult reprocessDeadLetters(UUID actorId, String actorName, List<UUID> ids) {
        List<UUID> queued = new ArrayList<>();
        List<String> skipped = new ArrayList<>();
        for (UUID id : ids) {
            try {
                perItemTx.executeWithoutResult(s -> requeue(actorId, actorName, id, RetryAttemptEntity.DLQ_REPROCESS));
                queued.add(id);
            } catch (ConflictException | NotFoundException e) {
                skipped.add(id + ": " + e.getMessage());
            }
        }
        return new ReprocessResult(queued, skipped);
    }

    private void requeue(UUID actorId, String actorName, UUID transactionId, String trigger) {
        TransactionEntity t = transactions.findById(transactionId)
                .orElseThrow(() -> new NotFoundException("Transaction", transactionId));
        if (!t.getStatus().isManuallyRetryable()) {
            throw new ConflictException("NOT_RETRYABLE",
                    "Only FAILED or DEAD_LETTER transactions can be retried (current: " + t.getStatus() + ")");
        }
        if (RetryAttemptEntity.DLQ_REPROCESS.equals(trigger) && t.getStatus() != TransactionStatus.DEAD_LETTER) {
            throw new ConflictException("NOT_DEAD_LETTER", "Transaction is not in the dead-letter queue");
        }
        Instant now = Instant.now(clock);
        TransactionStatus before = t.getStatus();
        int attempt = retries.findByTransactionIdOrderByExecutedAtAsc(transactionId).size() + 1;
        t.resetForReprocessing();
        retries.save(new RetryAttemptEntity(transactionId, attempt, trigger, "QUEUED",
                "previous status " + before, now, now, actorId));
        events.save(new TransactionEventEntity(transactionId,
                RetryAttemptEntity.MANUAL.equals(trigger) ? "MANUAL_RETRY" : "DLQ_REPROCESS",
                before, TransactionStatus.PENDING, null, actorName, now));
        outbox.enqueue(new TransactionMessage(transactionId, t.getCorrelationId(), TransactionMessage.SUBMITTED));
        audit.recordUserAction(actorId, trigger.equals(RetryAttemptEntity.MANUAL) ? "TRANSACTION_RETRIED"
                : "TRANSACTION_REPROCESSED", "TRANSACTION", transactionId, "from " + before);
    }
}
