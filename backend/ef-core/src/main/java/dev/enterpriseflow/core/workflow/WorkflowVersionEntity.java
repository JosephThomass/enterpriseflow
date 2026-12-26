package dev.enterpriseflow.core.workflow;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Immutable snapshot of a workflow's configuration. Transactions record which version they ran with. */
@Entity
@Table(name = "workflow_versions")
public class WorkflowVersionEntity {

    @Id
    private UUID id;

    @Column(name = "workflow_id", nullable = false)
    private UUID workflowId;

    @Column(name = "version_number", nullable = false)
    private int versionNumber;

    @Column(name = "validation_config", nullable = false, columnDefinition = "text")
    private String validationConfig;

    @Column(nullable = false, columnDefinition = "text")
    private String rules;

    @Column(name = "change_note", columnDefinition = "text")
    private String changeNote;

    @Column(name = "created_by")
    private UUID createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WorkflowVersionEntity() {
    }

    public WorkflowVersionEntity(UUID workflowId, int versionNumber, String validationConfig, String rules,
                                 String changeNote, UUID createdBy, Instant createdAt) {
        this.id = UUID.randomUUID();
        this.workflowId = workflowId;
        this.versionNumber = versionNumber;
        this.validationConfig = validationConfig;
        this.rules = rules;
        this.changeNote = changeNote;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getWorkflowId() { return workflowId; }
    public int getVersionNumber() { return versionNumber; }
    public String getValidationConfig() { return validationConfig; }
    public String getRules() { return rules; }
    public String getChangeNote() { return changeNote; }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
}
