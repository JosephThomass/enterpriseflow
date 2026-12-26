package dev.enterpriseflow.api.web.client;

import dev.enterpriseflow.api.security.AuthenticatedUser;
import dev.enterpriseflow.core.client.ApiUsageService;
import dev.enterpriseflow.core.client.ClientCommand;
import dev.enterpriseflow.core.client.ClientService;
import dev.enterpriseflow.core.client.ClientStatus;
import dev.enterpriseflow.core.client.ClientView;
import dev.enterpriseflow.core.common.PageResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/clients")
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
public class ClientController {

    public record ClientRequest(
            @NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 40) @Pattern(regexp = "[A-Za-z0-9_-]+", message = "letters, digits, - and _ only") String code,
            @Email @Size(max = 255) String contactEmail,
            Set<String> permissions,
            @DecimalMin(value = "0.01") BigDecimal maxInvoiceAmount,
            @Min(1) Integer dailyTransactionLimit,
            @Min(1) @Max(10000) Integer rateLimitPerMinute,
            UUID defaultWorkflowId,
            ClientStatus status,
            Long version) {

        ClientCommand toCommand() {
            return new ClientCommand(name, code, contactEmail, permissions, maxInvoiceAmount, dailyTransactionLimit,
                    rateLimitPerMinute, defaultWorkflowId, status, version);
        }
    }

    private final ClientService clients;
    private final ApiUsageService usage;

    public ClientController(ClientService clients, ApiUsageService usage) {
        this.clients = clients;
        this.usage = usage;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ClientView create(@AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody ClientRequest request) {
        return clients.create(me.id(), request.toCommand());
    }

    @GetMapping
    public PageResponse<ClientView> list(@RequestParam(required = false) String q,
                                         @RequestParam(required = false) ClientStatus status,
                                         @PageableDefault(size = 20, sort = "name", direction = Sort.Direction.ASC) Pageable pageable) {
        return clients.search(q, status, pageable);
    }

    @GetMapping("/{id}")
    public ClientView get(@PathVariable UUID id) {
        return clients.get(id);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ClientView update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id,
                             @Valid @RequestBody ClientRequest request) {
        return clients.update(me.id(), id, request.toCommand());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void delete(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        clients.delete(me.id(), id);
    }

    @GetMapping("/{id}/usage")
    public List<ApiUsageService.DailyUsage> usage(@PathVariable UUID id,
                                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        clients.get(id); // 404 if unknown
        LocalDate end = to == null ? LocalDate.now() : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        return usage.daily(id, start, end);
    }
}
