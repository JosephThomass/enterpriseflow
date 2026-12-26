package dev.enterpriseflow.core.transaction;

import dev.enterpriseflow.core.client.BusinessClientEntity;
import dev.enterpriseflow.core.client.BusinessClientRepository;
import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.PageResponse;
import dev.enterpriseflow.core.invoice.InvoiceEntity;
import dev.enterpriseflow.core.invoice.InvoiceRepository;
import dev.enterpriseflow.core.workflow.WorkflowRepository;
import dev.enterpriseflow.core.workflow.WorkflowVersionEntity;
import dev.enterpriseflow.core.workflow.WorkflowVersionRepository;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Read side for transaction monitoring (module H): search, detail, history, retries. */
@Service
public class TransactionQueryService {

    public record Filter(List<TransactionStatus> statuses, UUID clientId, Instant from, Instant to,
                         String invoiceNumber, String correlationId) {
    }

    public record Summary(UUID id, String correlationId, UUID clientId, String clientCode, String invoiceNumber,
                          TransactionStatus status, Instant submittedAt, Instant processedAt,
                          Long processingDurationMs, int retryCount, String failureCode, String failureReason) {
    }

    public record ResultView(String source, String code, String field, String message, String rejectedValue,
                             String severity, boolean passed) {
    }

    public record RetryView(UUID id, UUID transactionId, String invoiceNumber, int attemptNumber, String trigger,
                            String outcome, String errorMessage, Instant scheduledAt, Instant executedAt) {
    }

    public record EventView(String eventType, String fromStatus, String toStatus, String details, String actor,
                            Instant occurredAt) {
    }

    public record InvoiceSummary(UUID id, String sourceFormat, String supplierName, String supplierTaxId,
                                 String customerName, String currency, BigDecimal totalAmount, String rawFileUri) {
    }

    public record Detail(Summary transaction, String workflowName, Integer workflowVersion, Instant nextAttemptAt,
                         Instant processingStartedAt, InvoiceSummary invoice, List<ResultView> validationResults,
                         List<RetryView> retryAttempts) {
    }

    private final TransactionRepository transactions;
    private final TransactionEventRepository events;
    private final ValidationResultRepository results;
    private final RetryAttemptRepository retries;
    private final InvoiceRepository invoices;
    private final BusinessClientRepository clients;
    private final WorkflowVersionRepository workflowVersions;
    private final WorkflowRepository workflows;

    public TransactionQueryService(TransactionRepository transactions, TransactionEventRepository events,
                                   ValidationResultRepository results, RetryAttemptRepository retries,
                                   InvoiceRepository invoices, BusinessClientRepository clients,
                                   WorkflowVersionRepository workflowVersions, WorkflowRepository workflows) {
        this.transactions = transactions;
        this.events = events;
        this.results = results;
        this.retries = retries;
        this.invoices = invoices;
        this.clients = clients;
        this.workflowVersions = workflowVersions;
        this.workflows = workflows;
    }

    @Transactional(readOnly = true)
    public PageResponse<Summary> search(Filter f, Pageable pageable) {
        Specification<TransactionEntity> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.statuses() != null && !f.statuses().isEmpty()) {
                p.add(root.get("status").in(f.statuses()));
            }
            if (f.clientId() != null) {
                p.add(cb.equal(root.get("clientId"), f.clientId()));
            }
            if (f.from() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("submittedAt"), f.from()));
            }
            if (f.to() != null) {
                p.add(cb.lessThan(root.get("submittedAt"), f.to()));
            }
            if (f.invoiceNumber() != null && !f.invoiceNumber().isBlank()) {
                p.add(cb.like(cb.lower(root.get("invoiceNumber")), "%" + f.invoiceNumber().toLowerCase() + "%"));
            }
            if (f.correlationId() != null && !f.correlationId().isBlank()) {
                p.add(cb.equal(root.get("correlationId"), f.correlationId().trim()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        Page<TransactionEntity> page = transactions.findAll(spec, pageable);
        Map<UUID, String> codes = clientCodes(page.getContent().stream().map(TransactionEntity::getClientId)
                .collect(Collectors.toSet()));
        return PageResponse.from(page, t -> summary(t, codes.get(t.getClientId())));
    }

    @Transactional(readOnly = true)
    public Detail detail(UUID id, UUID restrictToClient) {
        TransactionEntity t = find(id, restrictToClient);
        InvoiceEntity inv = invoices.findById(t.getInvoiceId()).orElseThrow();
        String workflowName = null;
        Integer workflowVersion = null;
        if (t.getWorkflowVersionId() != null) {
            WorkflowVersionEntity v = workflowVersions.findById(t.getWorkflowVersionId()).orElse(null);
            if (v != null) {
                workflowVersion = v.getVersionNumber();
                workflowName = workflows.findById(v.getWorkflowId()).map(w -> w.getName()).orElse(null);
            }
        }
        return new Detail(summary(t, clientCodes(Set.of(t.getClientId())).get(t.getClientId())),
                workflowName, workflowVersion, t.getNextAttemptAt(), t.getProcessingStartedAt(),
                new InvoiceSummary(inv.getId(), inv.getSourceFormat().name(), inv.getSupplierName(),
                        inv.getSupplierTaxId(), inv.getCustomerName(), inv.getCurrency(), inv.getTotalAmount(),
                        inv.getRawFileUri()),
                results.findByTransactionIdOrderBySourceAscCodeAsc(id).stream()
                        .map(r -> new ResultView(r.getSource(), r.getCode(), r.getField(), r.getMessage(),
                                r.getRejectedValue(), r.getSeverity(), r.isPassed()))
                        .toList(),
                retries.findByTransactionIdOrderByExecutedAtAsc(id).stream()
                        .map(r -> retryView(r, t.getInvoiceNumber())).toList());
    }

    @Transactional(readOnly = true)
    public List<EventView> history(UUID id, UUID restrictToClient) {
        find(id, restrictToClient);
        return events.findByTransactionIdOrderByOccurredAtAsc(id).stream()
                .map(e -> new EventView(e.getEventType(), e.getFromStatus(), e.getToStatus(), e.getDetails(),
                        e.getActor(), e.getOccurredAt()))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<RetryView> retries(List<String> triggers, Pageable pageable) {
        Page<RetryAttemptEntity> page = triggers == null || triggers.isEmpty()
                ? retries.findAll(pageable) : retries.findByTriggerIn(triggers, pageable);
        Map<UUID, String> numbers = new HashMap<>();
        transactions.findAllById(page.getContent().stream().map(RetryAttemptEntity::getTransactionId)
                .collect(Collectors.toSet())).forEach(t -> numbers.put(t.getId(), t.getInvoiceNumber()));
        return PageResponse.from(page, r -> retryView(r, numbers.get(r.getTransactionId())));
    }

    private TransactionEntity find(UUID id, UUID restrictToClient) {
        return transactions.findById(id)
                .filter(t -> restrictToClient == null || t.getClientId().equals(restrictToClient))
                .orElseThrow(() -> new NotFoundException("Transaction", id));
    }

    private Map<UUID, String> clientCodes(Set<UUID> ids) {
        return clients.findAllById(ids).stream()
                .collect(Collectors.toMap(BusinessClientEntity::getId, BusinessClientEntity::getCode));
    }

    private static Summary summary(TransactionEntity t, String clientCode) {
        return new Summary(t.getId(), t.getCorrelationId(), t.getClientId(), clientCode, t.getInvoiceNumber(),
                t.getStatus(), t.getSubmittedAt(), t.getProcessedAt(), t.getProcessingDurationMs(), t.getRetryCount(),
                t.getFailureCode(), t.getFailureReason());
    }

    private static RetryView retryView(RetryAttemptEntity r, String invoiceNumber) {
        return new RetryView(r.getId(), r.getTransactionId(), invoiceNumber, r.getAttemptNumber(), r.getTrigger(),
                r.getOutcome(), r.getErrorMessage(), r.getScheduledAt(), r.getExecutedAt());
    }
}
