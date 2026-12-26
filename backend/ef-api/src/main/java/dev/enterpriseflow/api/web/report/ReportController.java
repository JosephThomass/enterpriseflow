package dev.enterpriseflow.api.web.report;

import dev.enterpriseflow.core.audit.AuditQueryService;
import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.PageResponse;
import dev.enterpriseflow.api.security.AuthenticatedUser;
import dev.enterpriseflow.core.reporting.ReportService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Analytics, CSV export (module K) and the audit log viewer. Date ranges are inclusive days in UTC. */
@RestController
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
public class ReportController {

    private final ReportService reports;
    private final AuditQueryService auditQueries;
    private final AuditService audit;

    public ReportController(ReportService reports, AuditQueryService auditQueries, AuditService audit) {
        this.reports = reports;
        this.auditQueries = auditQueries;
        this.audit = audit;
    }

    @GetMapping("/api/v1/reports/summary")
    public ReportService.Summary summary(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                         @RequestParam(required = false) UUID clientId) {
        return reports.summary(range(from, to, clientId));
    }

    @GetMapping("/api/v1/reports/transactions")
    public Map<String, Object> transactions(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                            @RequestParam(required = false) UUID clientId) {
        ReportService.Range r = range(from, to, clientId);
        return Map.of(
                "daily", reports.daily(r),
                "failures", reports.failures(r),
                "clients", reports.byClient(r));
    }

    @GetMapping("/api/v1/reports/export")
    public void export(@AuthenticationPrincipal AuthenticatedUser me,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(required = false) UUID clientId,
                       @RequestParam(required = false) List<String> status,
                       HttpServletResponse response) throws IOException {
        ReportService.Range r = range(from, to, clientId);
        audit.recordUserAction(me.id(), "REPORT_EXPORTED", "REPORT", null, "from=" + r.from() + " to=" + r.to());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"transactions-"
                + LocalDate.now(ZoneOffset.UTC) + ".csv\"");
        Writer writer = new OutputStreamWriter(response.getOutputStream(), StandardCharsets.UTF_8);
        reports.exportCsv(r, status, writer);
        writer.flush();
    }

    @GetMapping("/api/v1/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AuditQueryService.AuditView> auditLogs(
            @RequestParam(required = false) UUID actorUserId,
            @RequestParam(required = false) String action,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @PageableDefault(size = 50, sort = "occurredAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Instant start = from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = to == null ? null : to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        return auditQueries.search(new AuditQueryService.Filter(actorUserId, action, entityType, start, end), pageable);
    }

    private static ReportService.Range range(LocalDate from, LocalDate to, UUID clientId) {
        LocalDate end = to == null ? LocalDate.now(ZoneOffset.UTC) : to;
        LocalDate start = from == null ? end.minusDays(29) : from;
        if (start.isAfter(end)) {
            throw new InvalidRequestException("INVALID_RANGE", "'from' must not be after 'to'", "from");
        }
        if (start.plusDays(366).isBefore(end)) {
            throw new InvalidRequestException("RANGE_TOO_LONG", "Reports cover at most one year", "from");
        }
        return new ReportService.Range(start.atStartOfDay().toInstant(ZoneOffset.UTC),
                end.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC), clientId);
    }
}
