package dev.enterpriseflow.core.workflow;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.ForbiddenOperationException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Create, version, activate and resolve workflows (module F). */
@Service
public class WorkflowService {

    public record WorkflowView(UUID id, String name, String description, boolean active, boolean isDefault,
                               int currentVersion, WorkflowDefinition definition, String changeNote,
                               Instant updatedAt, long version) {
    }

    public record VersionView(UUID id, int versionNumber, WorkflowDefinition definition, String changeNote,
                              UUID createdBy, Instant createdAt) {
    }

    public record ResolvedWorkflow(UUID versionId, String workflowName, int versionNumber, WorkflowDefinition definition) {
    }

    public record RuleTypeInfo(RuleType type, String description, Map<String, String> params) {
    }

    private final WorkflowRepository workflows;
    private final WorkflowVersionRepository versions;
    private final AuditService audit;
    private final Clock clock;

    public WorkflowService(WorkflowRepository workflows, WorkflowVersionRepository versions, AuditService audit,
                           Clock clock) {
        this.workflows = workflows;
        this.versions = versions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public WorkflowView create(UUID actorId, String name, String description, WorkflowDefinition definition,
                               String changeNote) {
        if (workflows.existsByNameIgnoreCase(name.trim())) {
            throw new ConflictException("WORKFLOW_NAME_TAKEN", "A workflow named '" + name + "' already exists");
        }
        validate(definition);
        WorkflowEntity wf = workflows.save(new WorkflowEntity(name.trim(), description, actorId));
        versions.save(new WorkflowVersionEntity(wf.getId(), 1, definition.validationConfigJson(), definition.rulesJson(),
                changeNote == null ? "Initial version" : changeNote, actorId, Instant.now(clock)));
        audit.recordUserAction(actorId, "WORKFLOW_CREATED", "WORKFLOW", wf.getId(), name);
        return view(wf);
    }

    /** Every update is a new immutable version (WF-2); old transactions keep pointing at their version. */
    @Transactional
    public WorkflowView update(UUID actorId, UUID id, String name, String description, WorkflowDefinition definition,
                               String changeNote, Long expectedVersion) {
        WorkflowEntity wf = find(id);
        if (expectedVersion != null && expectedVersion != wf.getVersion()) {
            throw new ConflictException("STALE_DATA", "The workflow was changed by someone else. Reload and try again.");
        }
        validate(definition);
        wf.rename(name.trim(), description);
        int next = wf.nextVersion();
        versions.save(new WorkflowVersionEntity(wf.getId(), next, definition.validationConfigJson(),
                definition.rulesJson(), changeNote, actorId, Instant.now(clock)));
        audit.recordUserAction(actorId, "WORKFLOW_UPDATED", "WORKFLOW", id, "version=" + next);
        return view(wf);
    }

    @Transactional
    public WorkflowView setActive(UUID actorId, UUID id, boolean active) {
        WorkflowEntity wf = find(id);
        if (!active && wf.isDefaultWorkflow()) {
            throw new ForbiddenOperationException("CANNOT_DEACTIVATE_DEFAULT",
                    "The default workflow cannot be deactivated. Make another workflow the default first.");
        }
        wf.setActive(active);
        audit.recordUserAction(actorId, active ? "WORKFLOW_ACTIVATED" : "WORKFLOW_DEACTIVATED", "WORKFLOW", id, null);
        return view(wf);
    }

    @Transactional
    public WorkflowView makeDefault(UUID actorId, UUID id) {
        WorkflowEntity wf = find(id);
        if (!wf.isActive()) {
            throw new InvalidRequestException("WORKFLOW_INACTIVE", "Only an active workflow can be the default");
        }
        workflows.findFirstByDefaultWorkflowTrue().ifPresent(current -> {
            current.setDefaultWorkflow(false);
            workflows.saveAndFlush(current); // release the unique index before setting the new default
        });
        wf.setDefaultWorkflow(true);
        audit.recordUserAction(actorId, "WORKFLOW_SET_DEFAULT", "WORKFLOW", id, null);
        return view(wf);
    }

    @Transactional(readOnly = true)
    public List<WorkflowView> list() {
        return workflows.findAllByOrderByNameAsc().stream().map(this::view).toList();
    }

    @Transactional(readOnly = true)
    public WorkflowView get(UUID id) {
        return view(find(id));
    }

    @Transactional(readOnly = true)
    public List<VersionView> history(UUID id) {
        find(id);
        return versions.findByWorkflowIdOrderByVersionNumberDesc(id).stream()
                .map(v -> new VersionView(v.getId(), v.getVersionNumber(),
                        WorkflowDefinition.parse(v.getRules(), v.getValidationConfig()), v.getChangeNote(),
                        v.getCreatedBy(), v.getCreatedAt()))
                .toList();
    }

    /** The client's own workflow if it is active, otherwise the global default (WF-4). */
    @Transactional(readOnly = true)
    public ResolvedWorkflow resolveFor(UUID clientDefaultWorkflowId) {
        Optional<WorkflowEntity> chosen = Optional.ofNullable(clientDefaultWorkflowId)
                .flatMap(workflows::findById)
                .filter(WorkflowEntity::isActive)
                .or(() -> workflows.findFirstByDefaultWorkflowTrue().filter(WorkflowEntity::isActive));
        WorkflowEntity wf = chosen.orElseThrow(() -> new IllegalStateException("No active default workflow configured"));
        WorkflowVersionEntity v = versions.findByWorkflowIdAndVersionNumber(wf.getId(), wf.getCurrentVersion())
                .orElseThrow(() -> new IllegalStateException("Workflow " + wf.getName() + " has no current version"));
        return new ResolvedWorkflow(v.getId(), wf.getName(), v.getVersionNumber(),
                WorkflowDefinition.parse(v.getRules(), v.getValidationConfig()));
    }

    public List<RuleTypeInfo> ruleTypes() {
        return List.of(
                new RuleTypeInfo(RuleType.AMOUNT_THRESHOLD, "Fail invoices whose total exceeds a limit",
                        Map.of("maxAmount", "number")),
                new RuleTypeInfo(RuleType.SUPPLIER_VERIFICATION, "Check the supplier GSTIN format and a block list",
                        Map.of("requireGstinFormat", "boolean", "blockedTaxIds", "list of tax IDs")),
                new RuleTypeInfo(RuleType.DUPLICATE_DETECTION,
                        "Fail if the same supplier billed the same amount within N days",
                        Map.of("windowDays", "number")),
                new RuleTypeInfo(RuleType.CURRENCY_VALIDATION, "Allow only listed currencies",
                        Map.of("allowedCurrencies", "list of ISO codes")),
                new RuleTypeInfo(RuleType.MANDATORY_FIELDS, "Require extra fields",
                        Map.of("fields", "list, e.g. supplier.email, customer.taxId")));
    }

    private void validate(WorkflowDefinition definition) {
        if (definition.rules() == null || definition.rules().isEmpty()) {
            throw new InvalidRequestException("RULES_REQUIRED", "A workflow needs at least one business rule", "rules");
        }
        Set<RuleType> seen = new java.util.HashSet<>();
        for (WorkflowDefinition.RuleDefinition r : definition.rules()) {
            if (r.type() == null) {
                throw new InvalidRequestException("UNKNOWN_RULE_TYPE", "Every rule needs a valid type", "rules");
            }
            if (!seen.add(r.type())) {
                throw new InvalidRequestException("DUPLICATE_RULE", r.type() + " appears more than once", "rules");
            }
        }
    }

    private WorkflowEntity find(UUID id) {
        return workflows.findById(id).orElseThrow(() -> new NotFoundException("Workflow", id));
    }

    private WorkflowView view(WorkflowEntity wf) {
        WorkflowVersionEntity v = versions.findByWorkflowIdAndVersionNumber(wf.getId(), wf.getCurrentVersion())
                .orElseThrow(() -> new IllegalStateException("Missing version for workflow " + wf.getId()));
        return new WorkflowView(wf.getId(), wf.getName(), wf.getDescription(), wf.isActive(), wf.isDefaultWorkflow(),
                wf.getCurrentVersion(), WorkflowDefinition.parse(v.getRules(), v.getValidationConfig()),
                v.getChangeNote(), wf.getUpdatedAt(), wf.getVersion());
    }
}
