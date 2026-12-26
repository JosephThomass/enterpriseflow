package dev.enterpriseflow.core.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Remembers the response to an Idempotency-Key so a retried request gets the same answer (INGEST-7). */
@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKeyEntity {

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "client_id")
        private UUID clientId;

        @Column(name = "idem_key")
        private String idemKey;

        protected Key() {
        }

        public Key(UUID clientId, String idemKey) {
            this.clientId = clientId;
            this.idemKey = idemKey;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(clientId, k.clientId) && Objects.equals(idemKey, k.idemKey);
        }

        @Override
        public int hashCode() {
            return Objects.hash(clientId, idemKey);
        }
    }

    @EmbeddedId
    private Key id;

    @Column(name = "request_hash", nullable = false)
    private String requestHash;

    @Column(name = "response_status", nullable = false)
    private int responseStatus;

    @Column(name = "response_body", nullable = false, columnDefinition = "text")
    private String responseBody;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected IdempotencyKeyEntity() {
    }

    public IdempotencyKeyEntity(UUID clientId, String key, String requestHash, int responseStatus, String responseBody,
                                Instant createdAt, Instant expiresAt) {
        this.id = new Key(clientId, key);
        this.requestHash = requestHash;
        this.responseStatus = responseStatus;
        this.responseBody = responseBody;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public String getRequestHash() { return requestHash; }
    public int getResponseStatus() { return responseStatus; }
    public String getResponseBody() { return responseBody; }
    public Instant getExpiresAt() { return expiresAt; }
}
