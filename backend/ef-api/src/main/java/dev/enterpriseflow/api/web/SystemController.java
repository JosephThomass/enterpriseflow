package dev.enterpriseflow.api.web;

import dev.enterpriseflow.core.outbox.OutboxService;
import dev.enterpriseflow.core.transaction.TransactionRepository;
import dev.enterpriseflow.core.transaction.TransactionStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/** Public "is the API up" endpoint plus a detailed health view for the System Health page. */
@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    public record SystemInfo(String service, String status, Instant serverTime) {
    }

    public record Component(String status, String detail) {
    }

    public record Health(Instant checkedAt, Map<String, Component> components, Map<String, Long> transactionsByStatus,
                         long outboxPending, Long outboxOldestAgeSeconds, String messagingProvider) {
    }

    private final String applicationName;
    private final JdbcTemplate jdbc;
    private final ObjectProvider<StringRedisTemplate> redis;
    private final OutboxService outbox;
    private final TransactionRepository transactions;
    private final String workerUrl;
    private final String messagingProvider;

    public SystemController(@Value("${spring.application.name}") String applicationName, JdbcTemplate jdbc,
                            ObjectProvider<StringRedisTemplate> redis, OutboxService outbox,
                            TransactionRepository transactions,
                            @Value("${ef.worker-url:}") String workerUrl,
                            @Value("${ef.messaging.provider:kafka}") String messagingProvider) {
        this.applicationName = applicationName;
        this.jdbc = jdbc;
        this.redis = redis;
        this.outbox = outbox;
        this.transactions = transactions;
        this.workerUrl = workerUrl;
        this.messagingProvider = messagingProvider;
    }

    @GetMapping("/info")
    public SystemInfo info() {
        return new SystemInfo(applicationName, "UP", Instant.now());
    }

    @GetMapping("/health")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
    public Health health() {
        Map<String, Component> components = new LinkedHashMap<>();
        components.put("api", new Component("UP", applicationName));
        components.put("database", check(() -> {
            jdbc.queryForObject("select 1", Integer.class);
            return "PostgreSQL reachable";
        }));
        components.put("redis", check(() -> {
            StringRedisTemplate template = redis.getIfAvailable();
            if (template == null) {
                throw new IllegalStateException("not configured");
            }
            template.opsForValue().get("health-check");
            return "reachable";
        }));
        components.put("worker", workerUrl.isBlank() ? new Component("UNKNOWN", "EF_WORKER_URL not set")
                : check(() -> {
                    RestClient.create().get().uri(workerUrl + "/internal/status").retrieve().toBodilessEntity();
                    return "reachable at " + workerUrl;
                }));
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (TransactionStatus s : TransactionStatus.values()) {
            byStatus.put(s.name(), transactions.countByStatus(s));
        }
        Instant oldest = outbox.oldestPending();
        return new Health(Instant.now(), components, byStatus, outbox.pendingCount(),
                oldest == null ? null : Duration.between(oldest, Instant.now()).toSeconds(), messagingProvider);
    }

    private interface Probe {
        String run();
    }

    private static Component check(Probe probe) {
        try {
            return new Component("UP", probe.run());
        } catch (Exception e) {
            return new Component("DOWN", e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }
}
