package dev.enterpriseflow.core.client;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One API request made with an API key (CLIENT-5). */
@Entity
@Table(name = "api_usage_logs")
public class ApiUsageLogEntity {

    @Id
    private UUID id;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "credential_id")
    private UUID credentialId;

    @Column(nullable = false)
    private String method;

    @Column(nullable = false)
    private String path;

    @Column(name = "status_code", nullable = false)
    private int statusCode;

    @Column(name = "latency_ms", nullable = false)
    private int latencyMs;

    @Column(name = "correlation_id")
    private String correlationId;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    protected ApiUsageLogEntity() {
    }

    public ApiUsageLogEntity(UUID clientId, UUID credentialId, String method, String path, int statusCode,
                             int latencyMs, String correlationId, Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.credentialId = credentialId;
        this.method = method;
        this.path = path.length() > 255 ? path.substring(0, 255) : path;
        this.statusCode = statusCode;
        this.latencyMs = latencyMs;
        this.correlationId = correlationId;
        this.occurredAt = occurredAt;
    }
}
