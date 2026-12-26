package dev.enterpriseflow.core.validation;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

/** A configurable validation check (VAL-4). The check logic is selected by {@code code}; params are JSON. */
@Entity
@Table(name = "validation_rules")
public class ValidationRuleEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true)
    private String code;

    @Column(nullable = false)
    private String name;

    @Column(columnDefinition = "text")
    private String description;

    private String field;

    @Column(nullable = false, columnDefinition = "text")
    private String params;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Severity severity;

    @Column(nullable = false)
    private boolean enabled;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected ValidationRuleEntity() {
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public void configure(boolean enabled, Severity severity, String params) {
        this.enabled = enabled;
        this.severity = severity;
        this.params = params;
    }

    public UUID getId() { return id; }
    public String getCode() { return code; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getField() { return field; }
    public String getParams() { return params; }
    public Severity getSeverity() { return severity; }
    public boolean isEnabled() { return enabled; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
}
