package dev.enterpriseflow.core.ingestion;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.client.ApiUsageService;
import dev.enterpriseflow.core.client.BusinessClientEntity;
import dev.enterpriseflow.core.client.ClientService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.DomainException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.invoice.InvoiceEntity;
import dev.enterpriseflow.core.invoice.InvoicePayload;
import dev.enterpriseflow.core.invoice.InvoiceRepository;
import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import dev.enterpriseflow.core.invoice.SourceFormat;
import dev.enterpriseflow.core.outbox.OutboxService;
import dev.enterpriseflow.core.outbox.TransactionMessage;
import dev.enterpriseflow.core.storage.FileStorage;
import dev.enterpriseflow.core.transaction.TransactionEntity;
import dev.enterpriseflow.core.transaction.TransactionEventEntity;
import dev.enterpriseflow.core.transaction.TransactionEventRepository;
import dev.enterpriseflow.core.transaction.TransactionRepository;
import dev.enterpriseflow.core.transaction.TransactionStatus;
import dev.enterpriseflow.core.transform.CsvInvoiceReader;
import dev.enterpriseflow.core.transform.PayloadMapper;
import dev.enterpriseflow.core.transform.XmlInvoiceReader;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Accepts invoices (module C, module G steps 1-3): checks the client and its limits, rejects duplicate
 * invoice numbers, persists invoice + PENDING transaction + outbox event in ONE database transaction.
 * Batch uploads commit each invoice separately, so one bad row never blocks the rest.
 */
@Service
public class IngestionService {

    private final ClientService clients;
    private final ApiUsageService usage;
    private final InvoiceRepository invoices;
    private final TransactionRepository transactions;
    private final TransactionEventRepository events;
    private final OutboxService outbox;
    private final PayloadMapper mapper;
    private final XmlInvoiceReader xmlReader;
    private final CsvInvoiceReader csvReader;
    private final FileStorage storage;
    private final Validator validator;
    private final AuditService audit;
    private final TransactionTemplate perInvoiceTx;
    private final Clock clock;

    public IngestionService(ClientService clients, ApiUsageService usage, InvoiceRepository invoices,
                            TransactionRepository transactions, TransactionEventRepository events,
                            OutboxService outbox, PayloadMapper mapper, XmlInvoiceReader xmlReader,
                            CsvInvoiceReader csvReader, FileStorage storage, Validator validator,
                            AuditService audit, PlatformTransactionManager txManager, Clock clock) {
        this.clients = clients;
        this.usage = usage;
        this.invoices = invoices;
        this.transactions = transactions;
        this.events = events;
        this.outbox = outbox;
        this.mapper = mapper;
        this.xmlReader = xmlReader;
        this.csvReader = csvReader;
        this.storage = storage;
        this.validator = validator;
        this.audit = audit;
        this.perInvoiceTx = new TransactionTemplate(txManager);
        this.clock = clock;
    }

    /** Who submitted: a staff user id or null for API-key clients (used in history and audit). */
    public record Submitter(UUID userId, String name) {
    }

    @Transactional
    public SubmissionResult.Accepted submitJson(UUID clientId, InvoicePayload payload, String correlationId,
                                                Submitter submitter) {
        BusinessClientEntity client = clients.requireActive(clientId);
        checkDailyLimit(client, 1);
        return persist(client, mapper.toNormalized(payload), SourceFormat.JSON, null, correlationId, submitter);
    }

    public SubmissionResult.Batch submitXml(UUID clientId, byte[] file, String filename, String correlationId,
                                            Submitter submitter) {
        BusinessClientEntity client = clients.requireActive(clientId);
        List<InvoicePayload> payloads = xmlReader.read(file);
        String uri = store(client, file, filename, "application/xml");
        List<Indexed> rows = new ArrayList<>();
        for (int i = 0; i < payloads.size(); i++) {
            rows.add(new Indexed(i + 1, payloads.get(i)));
        }
        return submitBatch(client, rows, List.of(), SourceFormat.XML, uri, correlationId, submitter);
    }

    public SubmissionResult.Batch submitCsv(UUID clientId, byte[] file, String filename, String correlationId,
                                            Submitter submitter) {
        BusinessClientEntity client = clients.requireActive(clientId);
        CsvInvoiceReader.Result parsed = csvReader.read(file);
        String uri = store(client, file, filename, "text/csv");
        List<SubmissionResult.Rejected> parseErrors = parsed.errors().stream()
                .map(e -> new SubmissionResult.Rejected(e.row(), e.invoiceNumber(), "UNPARSEABLE_ROW",
                        List.of(new SubmissionResult.RowError(null, e.message()))))
                .toList();
        List<Indexed> rows = parsed.invoices().stream().map(p -> new Indexed(p.firstRow(), p.payload())).toList();
        return submitBatch(client, rows, parseErrors, SourceFormat.CSV, uri, correlationId, submitter);
    }

    public SubmissionResult.Batch submitJsonBatch(UUID clientId, List<InvoicePayload> payloads, String correlationId,
                                                  Submitter submitter) {
        BusinessClientEntity client = clients.requireActive(clientId);
        if (payloads.size() > 1000) {
            throw new InvalidRequestException("BATCH_TOO_LARGE", "A batch may contain at most 1000 invoices");
        }
        List<Indexed> rows = new ArrayList<>();
        for (int i = 0; i < payloads.size(); i++) {
            rows.add(new Indexed(i + 1, payloads.get(i)));
        }
        return submitBatch(client, rows, List.of(), SourceFormat.JSON, null, correlationId, submitter);
    }

    private record Indexed(int row, InvoicePayload payload) {
    }

    private SubmissionResult.Batch submitBatch(BusinessClientEntity client, List<Indexed> rows,
                                               List<SubmissionResult.Rejected> earlierRejections, SourceFormat format,
                                               String rawUri, String correlationId, Submitter submitter) {
        if (rows.isEmpty() && earlierRejections.isEmpty()) {
            throw new InvalidRequestException("EMPTY_BATCH", "The file contains no invoices", "file");
        }
        checkDailyLimit(client, rows.size());
        List<SubmissionResult.AcceptedRow> accepted = new ArrayList<>();
        List<SubmissionResult.Rejected> rejected = new ArrayList<>(earlierRejections);
        for (Indexed row : rows) {
            List<SubmissionResult.RowError> violations = violations(row.payload());
            if (!violations.isEmpty()) {
                rejected.add(new SubmissionResult.Rejected(row.row(), row.payload().invoiceNumber(),
                        "VALIDATION_FAILED", violations));
                continue;
            }
            try {
                SubmissionResult.Accepted result = perInvoiceTx.execute(s ->
                        persist(client, mapper.toNormalized(row.payload()), format, rawUri, correlationId, submitter));
                accepted.add(new SubmissionResult.AcceptedRow(row.row(), result));
            } catch (DomainException e) {
                rejected.add(new SubmissionResult.Rejected(row.row(), row.payload().invoiceNumber(), e.getCode(),
                        List.of(new SubmissionResult.RowError(null, e.getMessage()))));
            }
        }
        rejected.sort(Comparator.comparingInt(SubmissionResult.Rejected::row));
        audit.record(submitter.userId(), submitter.userId() == null ? AuditService.ACTOR_CLIENT : AuditService.ACTOR_USER,
                "BATCH_SUBMITTED", "CLIENT", client.getId(),
                format + " accepted=" + accepted.size() + " rejected=" + rejected.size());
        return new SubmissionResult.Batch(correlationId, rows.size() + earlierRejections.size(), accepted, rejected);
    }

    private SubmissionResult.Accepted persist(BusinessClientEntity client, NormalizedInvoice invoice, SourceFormat format,
                                              String rawUri, String correlationId, Submitter submitter) {
        if (client.getMaxInvoiceAmount() != null && invoice.totalAmount() != null
                && invoice.totalAmount().compareTo(client.getMaxInvoiceAmount()) > 0) {
            throw new InvalidRequestException("CLIENT_LIMIT_EXCEEDED", "Total " + invoice.totalAmount()
                    + " exceeds this client's maximum invoice amount of " + client.getMaxInvoiceAmount(), "totalAmount");
        }
        if (invoices.existsByClientIdAndInvoiceNumber(client.getId(), invoice.invoiceNumber())) {
            throw new ConflictException("DUPLICATE_INVOICE",
                    "Invoice number " + invoice.invoiceNumber() + " was already submitted by this client");
        }
        Instant now = Instant.now(clock);
        InvoiceEntity entity = InvoiceEntity.from(client.getId(), invoice, format, rawUri, now);
        try {
            invoices.saveAndFlush(entity);
        } catch (DataIntegrityViolationException e) {
            // two concurrent submissions of the same number: the unique constraint decides
            throw new ConflictException("DUPLICATE_INVOICE",
                    "Invoice number " + invoice.invoiceNumber() + " was already submitted by this client");
        }
        TransactionEntity t = transactions.save(new TransactionEntity(client.getId(), entity.getId(),
                invoice.invoiceNumber(), correlationId, now));
        events.save(new TransactionEventEntity(t.getId(), "SUBMITTED", null, TransactionStatus.PENDING,
                "format=" + format, submitter.name(), now));
        outbox.enqueue(new TransactionMessage(t.getId(), correlationId, TransactionMessage.SUBMITTED));
        return new SubmissionResult.Accepted(t.getId(), entity.getId(), invoice.invoiceNumber(), correlationId,
                TransactionStatus.PENDING.name());
    }

    private List<SubmissionResult.RowError> violations(InvoicePayload payload) {
        Set<ConstraintViolation<InvoicePayload>> found = validator.validate(payload);
        return found.stream()
                .map(v -> new SubmissionResult.RowError(v.getPropertyPath().toString(), v.getMessage()))
                .sorted(Comparator.comparing(SubmissionResult.RowError::field))
                .toList();
    }

    private void checkDailyLimit(BusinessClientEntity client, int incoming) {
        Integer limit = client.getDailyTransactionLimit();
        if (limit != null && usage.transactionsToday(client.getId()) + incoming > limit) {
            throw new InvalidRequestException("DAILY_LIMIT_EXCEEDED",
                    "This client's daily limit of " + limit + " transactions would be exceeded");
        }
    }

    private String store(BusinessClientEntity client, byte[] file, String filename, String contentType) {
        String safeName = filename == null ? "upload" : filename.replaceAll("[^A-Za-z0-9._-]", "_");
        String path = client.getCode() + "/" + LocalDate.now(clock) + "/" + UUID.randomUUID() + "-" + safeName;
        return storage.store(path, file, contentType);
    }
}
