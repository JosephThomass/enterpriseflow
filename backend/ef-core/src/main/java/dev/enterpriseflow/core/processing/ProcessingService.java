package dev.enterpriseflow.core.processing;

import dev.enterpriseflow.core.client.BusinessClientEntity;
import dev.enterpriseflow.core.client.BusinessClientRepository;
import dev.enterpriseflow.core.invoice.InvoiceEntity;
import dev.enterpriseflow.core.invoice.InvoiceRepository;
import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import dev.enterpriseflow.core.transaction.RetryAttemptEntity;
import dev.enterpriseflow.core.transaction.RetryAttemptRepository;
import dev.enterpriseflow.core.transaction.TransactionEntity;
import dev.enterpriseflow.core.transaction.TransactionEventEntity;
import dev.enterpriseflow.core.transaction.TransactionEventRepository;
import dev.enterpriseflow.core.transaction.TransactionRepository;
import dev.enterpriseflow.core.transaction.TransactionStatus;
import dev.enterpriseflow.core.transaction.ValidationResultEntity;
import dev.enterpriseflow.core.transaction.ValidationResultRepository;
import dev.enterpriseflow.core.validation.ValidationEngine;
import dev.enterpriseflow.core.validation.ValidationIssue;
import dev.enterpriseflow.core.workflow.WorkflowEvaluator;
import dev.enterpriseflow.core.workflow.WorkflowService;
import dev.enterpriseflow.core.workflow.rules.RuleContext;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Consumes one transaction (module G steps 4-7):
 * claim it atomically, run validation rules then workflow rules, record results and the final status.
 *
 * <p>Transient failures are recorded as RETRY_SCHEDULED and rethrown so the broker redelivers with
 * backoff; after maxRetries the transaction is DEAD_LETTER and the message is acknowledged.
 * Each phase runs in its own DB transaction (TransactionTemplate) so a failure in evaluation never
 * loses the claim or the retry bookkeeping.
 */
@Service
public class ProcessingService {

    private static final Logger log = LoggerFactory.getLogger(ProcessingService.class);

    public enum Outcome { SUCCESSFUL, FAILED, RETRY_SCHEDULED, DEAD_LETTER, SKIPPED }

    private final TransactionRepository transactions;
    private final InvoiceRepository invoices;
    private final BusinessClientRepository clients;
    private final TransactionEventRepository events;
    private final ValidationResultRepository results;
    private final RetryAttemptRepository retries;
    private final ValidationEngine validationEngine;
    private final WorkflowService workflowService;
    private final WorkflowEvaluator workflowEvaluator;
    private final RetryPolicy retryPolicy;
    private final ProcessingProperties properties;
    private final TransactionTemplate tx;
    private final Clock clock;

    public ProcessingService(TransactionRepository transactions, InvoiceRepository invoices,
                             BusinessClientRepository clients, TransactionEventRepository events,
                             ValidationResultRepository results, RetryAttemptRepository retries,
                             ValidationEngine validationEngine, WorkflowService workflowService,
                             WorkflowEvaluator workflowEvaluator, RetryPolicy retryPolicy,
                             ProcessingProperties properties, PlatformTransactionManager txManager, Clock clock) {
        this.transactions = transactions;
        this.invoices = invoices;
        this.clients = clients;
        this.events = events;
        this.results = results;
        this.retries = retries;
        this.validationEngine = validationEngine;
        this.workflowService = workflowService;
        this.workflowEvaluator = workflowEvaluator;
        this.retryPolicy = retryPolicy;
        this.properties = properties;
        this.tx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    public Outcome process(UUID transactionId) {
        MDC.put("transactionId", transactionId.toString());
        try {
            Instant now = Instant.now(clock);
            Integer claimed = tx.execute(s -> transactions.claim(transactionId, now,
                    now.minus(properties.staleProcessingTimeout())));
            if (claimed == null || claimed == 0) {
                log.info("Transaction {} already handled or not claimable; acknowledging duplicate delivery", transactionId);
                return Outcome.SKIPPED;
            }
            tx.executeWithoutResult(s -> events.save(new TransactionEventEntity(transactionId, "PROCESSING_STARTED",
                    null, TransactionStatus.PROCESSING, null, "worker", now)));
            try {
                return tx.execute(s -> evaluate(transactionId));
            } catch (TransientProcessingException | DataAccessException e) {
                Outcome outcome = tx.execute(s -> handleTransient(transactionId, e));
                if (outcome == Outcome.RETRY_SCHEDULED) {
                    throw e instanceof TransientProcessingException tpe ? tpe
                            : new TransientProcessingException(e.getMessage(), e);
                }
                return outcome;
            }
        } finally {
            MDC.remove("transactionId");
        }
    }

    private Outcome evaluate(UUID transactionId) {
        TransactionEntity t = transactions.findById(transactionId).orElseThrow();
        InvoiceEntity invoice = invoices.findWithItems(t.getInvoiceId()).orElseThrow();
        BusinessClientEntity client = clients.findById(t.getClientId()).orElseThrow();
        WorkflowService.ResolvedWorkflow workflow = workflowService.resolveFor(client.getDefaultWorkflowId());
        t.useWorkflowVersion(workflow.versionId());

        NormalizedInvoice normalized = invoice.toNormalized();
        results.deleteByTransaction(transactionId); // reprocessing replaces earlier results

        List<ValidationIssue> issues = new ArrayList<>(
                validationEngine.validate(normalized, workflow.definition().disabledValidationRules()));
        long blockingValidation = issues.stream().filter(ValidationIssue::isBlocking).count();
        if (blockingValidation == 0) {
            issues.addAll(workflowEvaluator.evaluate(workflow.definition(),
                    new RuleContext(t.getClientId(), invoice.getId(), normalized, t.getRetryCount())));
        }
        Instant now = Instant.now(clock);
        issues.forEach(i -> results.save(new ValidationResultEntity(transactionId, i, now)));

        List<ValidationIssue> blocking = issues.stream().filter(ValidationIssue::isBlocking).toList();
        TransactionStatus before = t.getStatus();
        if (blocking.isEmpty()) {
            t.complete(true, now, null, null);
        } else {
            ValidationIssue first = blocking.get(0);
            String code = ValidationIssue.SOURCE_WORKFLOW.equals(first.source())
                    ? "RULE_" + first.code() : "VALIDATION_FAILED";
            String reason = blocking.size() + " check(s) failed. First: " + first.code()
                    + (first.field() == null ? "" : " on " + first.field())
                    + (first.message() == null ? "" : " - " + first.message());
            t.complete(false, now, code, reason);
        }
        events.save(new TransactionEventEntity(transactionId, "PROCESSING_COMPLETED", before, t.getStatus(),
                "workflow=" + workflow.workflowName() + " v" + workflow.versionNumber()
                        + ", checks=" + issues.size() + ", failed=" + blocking.size(), "worker", now));
        log.info("Transaction {} -> {}", transactionId, t.getStatus());
        return t.getStatus() == TransactionStatus.SUCCESSFUL ? Outcome.SUCCESSFUL : Outcome.FAILED;
    }

    private Outcome handleTransient(UUID transactionId, Exception error) {
        TransactionEntity t = transactions.findById(transactionId).orElseThrow();
        Instant now = Instant.now(clock);
        String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
        TransactionStatus before = t.getStatus();
        if (retryPolicy.canRetry(t.getRetryCount())) {
            int attempt = t.getRetryCount() + 1;
            Duration delay = retryPolicy.delayForAttempt(attempt);
            t.scheduleRetry(now.plus(delay), message);
            retries.save(new RetryAttemptEntity(transactionId, attempt, RetryAttemptEntity.AUTOMATIC,
                    "SCHEDULED", message, now.plus(delay), now, null));
            events.save(new TransactionEventEntity(transactionId, "RETRY_SCHEDULED", before, t.getStatus(),
                    "attempt " + attempt + " in ~" + delay.toSeconds() + "s: " + message, "worker", now));
            log.warn("Transient failure for {} (attempt {}): {}", transactionId, attempt, message);
            return Outcome.RETRY_SCHEDULED;
        }
        t.deadLetter(now, "Gave up after " + t.getRetryCount() + " retries. Last error: " + message);
        retries.save(new RetryAttemptEntity(transactionId, t.getRetryCount() + 1, RetryAttemptEntity.AUTOMATIC,
                "EXHAUSTED", message, null, now, null));
        events.save(new TransactionEventEntity(transactionId, "MOVED_TO_DEAD_LETTER", before, t.getStatus(),
                message, "worker", now));
        log.error("Transaction {} moved to dead letter: {}", transactionId, message);
        return Outcome.DEAD_LETTER;
    }

    /** Called when the broker's own dead-letter topic/subscription delivers a message. */
    public void markDeadLetter(UUID transactionId, String reason) {
        tx.executeWithoutResult(s -> transactions.findById(transactionId).ifPresent(t -> {
            if (t.getStatus() == TransactionStatus.PROCESSING || t.getStatus() == TransactionStatus.RETRY_SCHEDULED) {
                Instant now = Instant.now(clock);
                TransactionStatus before = t.getStatus();
                t.deadLetter(now, reason);
                events.save(new TransactionEventEntity(transactionId, "MOVED_TO_DEAD_LETTER", before,
                        t.getStatus(), reason, "broker-dlq", now));
            }
        }));
    }
}
