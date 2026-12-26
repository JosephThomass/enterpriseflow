package dev.enterpriseflow.api.web.transaction;

import dev.enterpriseflow.api.security.Caller;
import dev.enterpriseflow.core.common.PageResponse;
import dev.enterpriseflow.core.transaction.RetryService;
import dev.enterpriseflow.core.transaction.TransactionQueryService;
import dev.enterpriseflow.core.transaction.TransactionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Transaction monitoring, retry management and the dead-letter queue (modules H and I). */
@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private static final String READ = "hasAnyRole('ADMIN','MANAGER','DEVELOPER') or hasAuthority('TRANSACTION_READ')";

    public record ReprocessRequest(@NotEmpty @Size(max = 200) List<UUID> transactionIds) {
    }

    private final TransactionQueryService queries;
    private final RetryService retryService;

    public TransactionController(TransactionQueryService queries, RetryService retryService) {
        this.queries = queries;
        this.retryService = retryService;
    }

    @GetMapping
    @PreAuthorize(READ)
    public PageResponse<TransactionQueryService.Summary> search(
            @RequestParam(required = false) List<TransactionStatus> status,
            @RequestParam(required = false) UUID clientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String invoiceNumber,
            @RequestParam(required = false) String correlationId,
            @PageableDefault(size = 20, sort = "submittedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        UUID scope = Caller.current().scopeClientId(clientId);
        return queries.search(new TransactionQueryService.Filter(status, scope, from, to, invoiceNumber, correlationId),
                pageable);
    }

    @GetMapping("/dead-letter")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
    public PageResponse<TransactionQueryService.Summary> deadLetter(
            @RequestParam(required = false) UUID clientId,
            @PageableDefault(size = 20, sort = "submittedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return queries.search(new TransactionQueryService.Filter(List.of(TransactionStatus.DEAD_LETTER), clientId,
                null, null, null, null), pageable);
    }

    @PostMapping("/dead-letter/reprocess")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public RetryService.ReprocessResult reprocess(@Valid @RequestBody ReprocessRequest request) {
        Caller caller = Caller.current();
        return retryService.reprocessDeadLetters(caller.userId(), caller.displayName(), request.transactionIds());
    }

    @GetMapping("/retries")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
    public PageResponse<TransactionQueryService.RetryView> retries(
            @RequestParam(required = false) List<String> trigger,
            @PageableDefault(size = 20, sort = "executedAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return queries.retries(trigger, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    public TransactionQueryService.Detail get(@PathVariable UUID id) {
        Caller caller = Caller.current();
        return queries.detail(id, caller.isClient() ? caller.clientId() : null);
    }

    @GetMapping("/{id}/history")
    @PreAuthorize(READ)
    public List<TransactionQueryService.EventView> history(@PathVariable UUID id) {
        Caller caller = Caller.current();
        return queries.history(id, caller.isClient() ? caller.clientId() : null);
    }

    @PostMapping("/{id}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public void retry(@PathVariable UUID id) {
        Caller caller = Caller.current();
        retryService.retry(caller.userId(), caller.displayName(), id);
    }
}
