package dev.enterpriseflow.core.validation;

import dev.enterpriseflow.core.audit.AuditService;
import dev.enterpriseflow.core.common.ConflictException;
import dev.enterpriseflow.core.common.InvalidRequestException;
import dev.enterpriseflow.core.common.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lets managers enable/disable rules, change severity and parameters (VAL-4). */
@Service
public class ValidationRuleService {

    public record RuleView(UUID id, String code, String name, String description, String field, String params,
                           Severity severity, boolean enabled, Instant updatedAt, long version) {

        static RuleView of(ValidationRuleEntity r) {
            return new RuleView(r.getId(), r.getCode(), r.getName(), r.getDescription(), r.getField(), r.getParams(),
                    r.getSeverity(), r.isEnabled(), r.getUpdatedAt(), r.getVersion());
        }
    }

    private final ValidationRuleRepository rules;
    private final AuditService audit;

    public ValidationRuleService(ValidationRuleRepository rules, AuditService audit) {
        this.rules = rules;
        this.audit = audit;
    }

    @Transactional(readOnly = true)
    public List<RuleView> list() {
        return rules.findAllByOrderByCodeAsc().stream().map(RuleView::of).toList();
    }

    @Transactional
    public RuleView update(UUID actorId, UUID id, boolean enabled, Severity severity, String params, Long version) {
        ValidationRuleEntity rule = rules.findById(id).orElseThrow(() -> new NotFoundException("Validation rule", id));
        if (version != null && version != rule.getVersion()) {
            throw new ConflictException("STALE_DATA", "The rule was changed by someone else. Reload and try again.");
        }
        String normalizedParams = params == null || params.isBlank() ? "{}" : params.trim();
        try {
            JsonParams.parse(normalizedParams);
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException("INVALID_PARAMS", "params must be a JSON object", "params");
        }
        rule.configure(enabled, severity, normalizedParams);
        audit.recordUserAction(actorId, "VALIDATION_RULE_UPDATED", "VALIDATION_RULE", id,
                rule.getCode() + " enabled=" + enabled + " severity=" + severity);
        return RuleView.of(rule);
    }
}
