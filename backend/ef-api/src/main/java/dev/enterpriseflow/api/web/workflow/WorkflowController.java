package dev.enterpriseflow.api.web.workflow;

import dev.enterpriseflow.api.security.AuthenticatedUser;
import dev.enterpriseflow.core.validation.Severity;
import dev.enterpriseflow.core.validation.ValidationRuleService;
import dev.enterpriseflow.core.workflow.WorkflowDefinition;
import dev.enterpriseflow.core.workflow.WorkflowService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Workflow management (module F) and global validation rule configuration (VAL-4). */
@RestController
@PreAuthorize("hasAnyRole('ADMIN','MANAGER','DEVELOPER')")
public class WorkflowController {

    public record WorkflowRequest(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 2000) String description,
            @NotEmpty List<WorkflowDefinition.RuleDefinition> rules,
            Set<String> disabledValidationRules,
            @Size(max = 500) String changeNote,
            Long version) {

        WorkflowDefinition definition() {
            return new WorkflowDefinition(rules, disabledValidationRules == null ? Set.of() : disabledValidationRules);
        }
    }

    public record RuleUpdateRequest(@NotNull Boolean enabled, @NotNull Severity severity, String params, Long version) {
    }

    private final WorkflowService workflows;
    private final ValidationRuleService validationRules;

    public WorkflowController(WorkflowService workflows, ValidationRuleService validationRules) {
        this.workflows = workflows;
        this.validationRules = validationRules;
    }

    @PostMapping("/api/v1/workflows")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public WorkflowService.WorkflowView create(@AuthenticationPrincipal AuthenticatedUser me,
                                               @Valid @RequestBody WorkflowRequest request) {
        return workflows.create(me.id(), request.name(), request.description(), request.definition(), request.changeNote());
    }

    @GetMapping("/api/v1/workflows")
    public List<WorkflowService.WorkflowView> list() {
        return workflows.list();
    }

    @GetMapping("/api/v1/workflows/rule-types")
    public List<WorkflowService.RuleTypeInfo> ruleTypes() {
        return workflows.ruleTypes();
    }

    @GetMapping("/api/v1/workflows/{id}")
    public WorkflowService.WorkflowView get(@PathVariable UUID id) {
        return workflows.get(id);
    }

    @PutMapping("/api/v1/workflows/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public WorkflowService.WorkflowView update(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id,
                                               @Valid @RequestBody WorkflowRequest request) {
        return workflows.update(me.id(), id, request.name(), request.description(), request.definition(),
                request.changeNote(), request.version());
    }

    @GetMapping("/api/v1/workflows/{id}/versions")
    public List<WorkflowService.VersionView> versions(@PathVariable UUID id) {
        return workflows.history(id);
    }

    @PostMapping("/api/v1/workflows/{id}/activate")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public WorkflowService.WorkflowView activate(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        return workflows.setActive(me.id(), id, true);
    }

    @PostMapping("/api/v1/workflows/{id}/deactivate")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public WorkflowService.WorkflowView deactivate(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        return workflows.setActive(me.id(), id, false);
    }

    @PostMapping("/api/v1/workflows/{id}/default")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public WorkflowService.WorkflowView makeDefault(@AuthenticationPrincipal AuthenticatedUser me, @PathVariable UUID id) {
        return workflows.makeDefault(me.id(), id);
    }

    @GetMapping("/api/v1/validation-rules")
    public List<ValidationRuleService.RuleView> validationRules() {
        return validationRules.list();
    }

    @PutMapping("/api/v1/validation-rules/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','MANAGER')")
    public ValidationRuleService.RuleView updateValidationRule(@AuthenticationPrincipal AuthenticatedUser me,
                                                              @PathVariable UUID id,
                                                              @Valid @RequestBody RuleUpdateRequest request) {
        return validationRules.update(me.id(), id, request.enabled(), request.severity(), request.params(),
                request.version());
    }
}
