package dev.enterpriseflow.core.client;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;

/** A business that integrates with EnterpriseFlow through API keys (module B). */
@Entity
@Table(name = "business_clients")
public class BusinessClientEntity {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(name = "contact_email")
    private String contactEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClientStatus status = ClientStatus.ACTIVE;

    @Convert(converter = PermissionSetConverter.class)
    @Column(nullable = false)
    private Set<ClientPermission> permissions = EnumSet.noneOf(ClientPermission.class);

    @Column(name = "max_invoice_amount")
    private BigDecimal maxInvoiceAmount;

    @Column(name = "daily_transaction_limit")
    private Integer dailyTransactionLimit;

    @Column(name = "rate_limit_per_minute", nullable = false)
    private int rateLimitPerMinute = 60;

    @Column(name = "default_workflow_id")
    private UUID defaultWorkflowId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    private long version;

    protected BusinessClientEntity() {
    }

    public BusinessClientEntity(String name, String code) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.code = code;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void update(String name, String contactEmail, Set<ClientPermission> permissions, BigDecimal maxInvoiceAmount,
                       Integer dailyTransactionLimit, int rateLimitPerMinute, UUID defaultWorkflowId) {
        this.name = name;
        this.contactEmail = contactEmail;
        this.permissions = permissions.isEmpty() ? EnumSet.noneOf(ClientPermission.class) : EnumSet.copyOf(permissions);
        this.maxInvoiceAmount = maxInvoiceAmount;
        this.dailyTransactionLimit = dailyTransactionLimit;
        this.rateLimitPerMinute = rateLimitPerMinute;
        this.defaultWorkflowId = defaultWorkflowId;
    }

    public void changeStatus(ClientStatus status) {
        this.status = status;
    }

    public void softDelete(Instant now) {
        this.status = ClientStatus.DELETED;
        this.deletedAt = now;
    }

    public boolean isActive() {
        return status == ClientStatus.ACTIVE;
    }

    public UUID getId() { return id; }
    public String getName() { return name; }
    public String getCode() { return code; }
    public String getContactEmail() { return contactEmail; }
    public ClientStatus getStatus() { return status; }
    public Set<ClientPermission> getPermissions() { return permissions; }
    public BigDecimal getMaxInvoiceAmount() { return maxInvoiceAmount; }
    public Integer getDailyTransactionLimit() { return dailyTransactionLimit; }
    public int getRateLimitPerMinute() { return rateLimitPerMinute; }
    public UUID getDefaultWorkflowId() { return defaultWorkflowId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
