package dev.enterpriseflow.core.client;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * An API key. The full key ({@code ef_live_<prefix>_<secret>}) is shown once; only the prefix
 * (for lookup) and a SHA-256 hash of the secret are stored (SEC: never store plain-text keys).
 */
@Entity
@Table(name = "api_credentials")
public class ApiCredentialEntity {

    public static final String STATUS_ACTIVE = "ACTIVE";
    public static final String STATUS_REVOKED = "REVOKED";

    @Id
    private UUID id;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "key_prefix", nullable = false, unique = true)
    private String keyPrefix;

    @Column(name = "key_hash", nullable = false)
    private String keyHash;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String status = STATUS_ACTIVE;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected ApiCredentialEntity() {
    }

    public ApiCredentialEntity(UUID clientId, String keyPrefix, String keyHash, String name, UUID createdBy,
                               Instant createdAt, Instant expiresAt) {
        this.id = UUID.randomUUID();
        this.clientId = clientId;
        this.keyPrefix = keyPrefix;
        this.keyHash = keyHash;
        this.name = name;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now) {
        return STATUS_ACTIVE.equals(status) && (expiresAt == null || expiresAt.isAfter(now));
    }

    public void revoke(Instant now) {
        this.status = STATUS_REVOKED;
        this.revokedAt = now;
    }

    public void touch(Instant now) {
        this.lastUsedAt = now;
    }

    public UUID getId() { return id; }
    public UUID getClientId() { return clientId; }
    public String getKeyPrefix() { return keyPrefix; }
    public String getKeyHash() { return keyHash; }
    public String getName() { return name; }
    public String getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastUsedAt() { return lastUsedAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getRevokedAt() { return revokedAt; }
}
