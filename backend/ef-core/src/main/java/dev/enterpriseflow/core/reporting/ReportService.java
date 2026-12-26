package dev.enterpriseflow.core.reporting;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Analytics from real data only (module K, NFR-6): plain SQL aggregates over the transactions table. */
@Service
public class ReportService {

    public record Range(Instant from, Instant to, UUID clientId) {
    }

    public record Summary(long total, long successful, long failed, long deadLetter, long pending,
                          double successRate, Double avgProcessingMs) {
    }

    public record DailyVolume(LocalDate day, long total, long successful, long failed) {
    }

    public record FailureBucket(String failureCode, long count) {
    }

    public record ClientStats(UUID clientId, String clientCode, String clientName, long total, long successful,
                              long failed, Double avgProcessingMs) {
    }

    private static final String WHERE = """
             where t.submitted_at >= :from and t.submitted_at < :to
               and (cast(:clientId as uuid) is null or t.client_id = cast(:clientId as uuid))
            """;

    private final NamedParameterJdbcTemplate jdbc;

    public ReportService(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional(readOnly = true)
    public Summary summary(Range r) {
        return jdbc.queryForObject("""
                select count(*) as total,
                       count(*) filter (where status = 'SUCCESSFUL') as successful,
                       count(*) filter (where status = 'FAILED') as failed,
                       count(*) filter (where status = 'DEAD_LETTER') as dead_letter,
                       count(*) filter (where status in ('PENDING','PROCESSING','RETRY_SCHEDULED')) as pending,
                       avg(processing_duration_ms) filter (where status in ('SUCCESSFUL','FAILED')) as avg_ms
                from transactions t
                """ + WHERE, params(r), (rs, i) -> {
            long ok = rs.getLong("successful");
            long failed = rs.getLong("failed");
            long dead = rs.getLong("dead_letter");
            long finished = ok + failed + dead;
            double avg = rs.getDouble("avg_ms");
            return new Summary(rs.getLong("total"), ok, failed, dead, rs.getLong("pending"),
                    finished == 0 ? 0.0 : Math.round(ok * 10000.0 / finished) / 100.0,
                    rs.wasNull() ? null : Math.round(avg * 10) / 10.0);
        });
    }

    @Transactional(readOnly = true)
    public List<DailyVolume> daily(Range r) {
        return jdbc.query("""
                select (t.submitted_at at time zone 'UTC')::date as day,
                       count(*) as total,
                       count(*) filter (where status = 'SUCCESSFUL') as successful,
                       count(*) filter (where status in ('FAILED','DEAD_LETTER')) as failed
                from transactions t
                """ + WHERE + " group by 1 order by 1", params(r),
                (rs, i) -> new DailyVolume(rs.getDate("day").toLocalDate(), rs.getLong("total"),
                        rs.getLong("successful"), rs.getLong("failed")));
    }

    @Transactional(readOnly = true)
    public List<FailureBucket> failures(Range r) {
        return jdbc.query("""
                select coalesce(t.failure_code, 'UNKNOWN') as code, count(*) as n
                from transactions t
                """ + WHERE + " and t.status in ('FAILED','DEAD_LETTER') group by 1 order by 2 desc", params(r),
                (rs, i) -> new FailureBucket(rs.getString("code"), rs.getLong("n")));
    }

    @Transactional(readOnly = true)
    public List<ClientStats> byClient(Range r) {
        return jdbc.query("""
                select c.id, c.code, c.name, count(*) as total,
                       count(*) filter (where t.status = 'SUCCESSFUL') as successful,
                       count(*) filter (where t.status in ('FAILED','DEAD_LETTER')) as failed,
                       avg(t.processing_duration_ms) as avg_ms
                from transactions t join business_clients c on c.id = t.client_id
                """ + WHERE + " group by c.id, c.code, c.name order by total desc", params(r),
                (rs, i) -> {
                    double avg = rs.getDouble("avg_ms");
                    Double avgMs = rs.wasNull() ? null : Math.round(avg * 10) / 10.0;
                    return new ClientStats(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("name"),
                            rs.getLong("total"), rs.getLong("successful"), rs.getLong("failed"), avgMs);
                });
    }

    /** Streams matching transactions as CSV without loading them all into memory (REPORT-3). */
    @Transactional(readOnly = true)
    public void exportCsv(Range r, List<String> statuses, Writer out) {
        MapSqlParameterSource p = params(r);
        String statusFilter = "";
        if (statuses != null && !statuses.isEmpty()) {
            statusFilter = " and t.status in (:statuses)";
            p.addValue("statuses", statuses);
        }
        write(out, "transaction_id,correlation_id,client_code,invoice_number,status,submitted_at,processed_at,"
                + "processing_ms,retry_count,failure_code,failure_reason\n");
        jdbc.query("""
                select t.id, t.correlation_id, c.code, t.invoice_number, t.status, t.submitted_at, t.processed_at,
                       t.processing_duration_ms, t.retry_count, t.failure_code, t.failure_reason
                from transactions t join business_clients c on c.id = t.client_id
                """ + WHERE + statusFilter + " order by t.submitted_at desc", p, rs -> {
            List<String> cols = new ArrayList<>();
            cols.add(rs.getString(1));
            cols.add(rs.getString(2));
            cols.add(rs.getString(3));
            cols.add(rs.getString(4));
            cols.add(rs.getString(5));
            cols.add(ts(rs.getTimestamp(6)));
            cols.add(ts(rs.getTimestamp(7)));
            cols.add(rs.getString(8));
            cols.add(rs.getString(9));
            cols.add(rs.getString(10));
            cols.add(rs.getString(11));
            write(out, String.join(",", cols.stream().map(ReportService::csv).toList()) + "\n");
        });
    }

    private static MapSqlParameterSource params(Range r) {
        return new MapSqlParameterSource()
                .addValue("from", Timestamp.from(r.from()))
                .addValue("to", Timestamp.from(r.to()))
                .addValue("clientId", r.clientId() == null ? null : r.clientId().toString());
    }

    private static String ts(Timestamp t) {
        return t == null ? "" : t.toInstant().toString();
    }

    /** Quotes values and neutralises spreadsheet formulas (CSV injection, SEC-5). */
    static String csv(String value) {
        if (value == null) {
            return "";
        }
        String v = value;
        if (!v.isEmpty() && "=+-@\t\r".indexOf(v.charAt(0)) >= 0) {
            v = "'" + v;
        }
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("'")) {
            v = "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private static void write(Writer out, String s) {
        try {
            out.write(s);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
