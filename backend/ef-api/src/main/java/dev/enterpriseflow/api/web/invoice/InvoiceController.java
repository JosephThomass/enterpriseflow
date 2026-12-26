package dev.enterpriseflow.api.web.invoice;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.api.security.Caller;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.PageResponse;
import dev.enterpriseflow.core.common.RequestContext;
import dev.enterpriseflow.core.ingestion.IdempotencyService;
import dev.enterpriseflow.core.ingestion.IngestionService;
import dev.enterpriseflow.core.ingestion.SubmissionResult;
import dev.enterpriseflow.core.invoice.InvoicePayload;
import dev.enterpriseflow.core.invoice.InvoiceQueryService;
import dev.enterpriseflow.core.transform.InvoiceWriter;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.slf4j.MDC;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Invoice ingestion in three formats (module C). Staff pick the client with ?clientId=; API-key callers
 * always submit for their own client. Submissions return 202: processing happens asynchronously.
 */
@RestController
@RequestMapping("/api/v1/invoices")
public class InvoiceController {

    private static final String STAFF = "hasAnyRole('ADMIN','MANAGER','DEVELOPER')";

    private final IngestionService ingestion;
    private final IdempotencyService idempotency;
    private final InvoiceQueryService queries;
    private final InvoiceWriter writer;
    private final ObjectMapper mapper;

    public InvoiceController(IngestionService ingestion, IdempotencyService idempotency, InvoiceQueryService queries,
                             InvoiceWriter writer, ObjectMapper mapper) {
        this.ingestion = ingestion;
        this.idempotency = idempotency;
        this.queries = queries;
        this.writer = writer;
        this.mapper = mapper;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(STAFF + " or hasAuthority('INVOICE_SUBMIT')")
    public ResponseEntity<SubmissionResult.Accepted> submit(
            @RequestParam(required = false) UUID clientId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody InvoicePayload payload) throws JsonProcessingException {
        Caller caller = Caller.current();
        UUID client = requireClient(caller, clientId);
        IdempotencyService.Replayable<SubmissionResult.Accepted> result = idempotency.execute(client, idempotencyKey,
                mapper.writeValueAsBytes(payload), SubmissionResult.Accepted.class, 202,
                () -> ingestion.submitJson(client, payload, correlationId(), submitter(caller)));
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .header("Idempotent-Replayed", String.valueOf(result.replayed()))
                .body(result.body());
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(STAFF + " or hasAuthority('INVOICE_SUBMIT')")
    public ResponseEntity<SubmissionResult.Batch> uploadXml(@RequestParam(required = false) UUID clientId,
                                                            @RequestPart("file") MultipartFile file) {
        Caller caller = Caller.current();
        UUID client = requireClient(caller, clientId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestion.submitXml(client, UploadChecks.xml(file),
                file.getOriginalFilename(), correlationId(), submitter(caller)));
    }

    @PostMapping(value = "/bulk", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(STAFF + " or hasAuthority('BULK_UPLOAD')")
    public ResponseEntity<SubmissionResult.Batch> uploadCsv(@RequestParam(required = false) UUID clientId,
                                                            @RequestPart("file") MultipartFile file) {
        Caller caller = Caller.current();
        UUID client = requireClient(caller, clientId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(ingestion.submitCsv(client, UploadChecks.csv(file),
                file.getOriginalFilename(), correlationId(), submitter(caller)));
    }

    @PostMapping(value = "/bulk", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize(STAFF + " or hasAuthority('BULK_UPLOAD')")
    public ResponseEntity<SubmissionResult.Batch> bulkJson(@RequestParam(required = false) UUID clientId,
                                                           @RequestBody List<InvoicePayload> payloads) {
        Caller caller = Caller.current();
        UUID client = requireClient(caller, clientId);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ingestion.submitJsonBatch(client, payloads, correlationId(), submitter(caller)));
    }

    @GetMapping
    @PreAuthorize(STAFF + " or hasAuthority('INVOICE_READ')")
    public PageResponse<InvoiceQueryService.InvoiceRow> list(
            @RequestParam(required = false) UUID clientId,
            @RequestParam(required = false) String invoiceNumber,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String currency,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        UUID scope = Caller.current().scopeClientId(clientId);
        return queries.search(new InvoiceQueryService.Filter(scope, invoiceNumber, from, to, currency), pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(STAFF + " or hasAuthority('INVOICE_READ')")
    public ResponseEntity<?> get(@PathVariable UUID id, @RequestParam(defaultValue = "json") String format) {
        Caller caller = Caller.current();
        InvoiceQueryService.InvoiceDetail detail = queries.detail(id, caller.isClient() ? caller.clientId() : null);
        if ("xml".equalsIgnoreCase(format)) {
            return ResponseEntity.ok().contentType(MediaType.APPLICATION_XML).body(writer.toXml(detail.normalized()));
        }
        return ResponseEntity.ok(detail);
    }

    private static UUID requireClient(Caller caller, UUID requested) {
        UUID client = caller.scopeClientId(requested);
        if (client == null) {
            throw new InvalidRequestException("CLIENT_REQUIRED", "Pass ?clientId= to submit on behalf of a client",
                    "clientId");
        }
        return client;
    }

    private static IngestionService.Submitter submitter(Caller caller) {
        return new IngestionService.Submitter(caller.userId(), (caller.isClient() ? "client:" : "user:")
                + caller.displayName());
    }

    private static String correlationId() {
        String id = MDC.get(RequestContext.CORRELATION_ID);
        return id == null ? UUID.randomUUID().toString() : id;
    }
}
