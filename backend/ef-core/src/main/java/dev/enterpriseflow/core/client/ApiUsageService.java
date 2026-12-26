package dev.enterpriseflow.core.client;

import java.sql.Date;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Records API-key requests off the request thread and reports per-client usage (CLIENT-5). */
@Service
public class ApiUsageService {

    private final ApiUsageLogRepository logs;
    private final ApiKeyService apiKeys;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ApiUsageService(ApiUsageLogRepository logs, ApiKeyService apiKeys, JdbcTemplate jdbc, Clock clock) {
        this.logs = logs;
        this.apiKeys = apiKeys;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    public record DailyUsage(LocalDate day, long requests, long errors, double avgLatencyMs) {
    }

    @Async
    @Transactional
    public void record(UUID clientId, UUID credentialId, String method, String path, int status, int latencyMs,
                       String correlationId) {
        logs.save(new ApiUsageLogEntity(clientId, credentialId, method, path, status, latencyMs, correlationId,
                Instant.now(clock)));
        apiKeys.markUsed(credentialId);
    }

    @Transactional(readOnly = true)
    public List<DailyUsage> daily(UUID clientId, LocalDate from, LocalDate to) {
        return jdbc.query("""
                select date_trunc('day', occurred_at at time zone 'UTC')::date as day,
                       count(*) as requests,
                       count(*) filter (where status_code >= 400) as errors,
                       coalesce(avg(latency_ms), 0) as avg_latency
                from api_usage_logs
                where client_id = ? and occurred_at >= ? and occurred_at < ?
                group by 1 order by 1
                """,
                (rs, i) -> new DailyUsage(rs.getDate("day").toLocalDate(), rs.getLong("requests"),
                        rs.getLong("errors"), rs.getDouble("avg_latency")),
                clientId,
                java.sql.Timestamp.from(from.atStartOfDay().toInstant(ZoneOffset.UTC)),
                java.sql.Timestamp.from(to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC)));
    }

    /** Transactions submitted by the client today (UTC), used for the daily limit (CLIENT-4). */
    @Transactional(readOnly = true)
    public long transactionsToday(UUID clientId) {
        Long n = jdbc.queryForObject(
                "select count(*) from transactions where client_id = ? and submitted_at >= ?",
                Long.class, clientId, Date.valueOf(LocalDate.now(clock)));
        return n == null ? 0 : n;
    }
}
