package dev.enterpriseflow.core.workflow;

import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.validation.Severity;
import dev.enterpriseflow.core.validation.ValidationIssue;
import dev.enterpriseflow.core.workflow.rules.BusinessRule;
import dev.enterpriseflow.core.workflow.rules.RuleContext;
import dev.enterpriseflow.core.workflow.rules.RuleOutcome;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Runs a workflow's business rules in their configured order (processing sequence, WF-1). */
@Component
public class WorkflowEvaluator {

    private final Map<RuleType, BusinessRule> rules = new EnumMap<>(RuleType.class);

    public WorkflowEvaluator(List<BusinessRule> implementations) {
        implementations.forEach(r -> rules.put(r.type(), r));
    }

    /** Evaluates all rules (so every result is visible), in order. */
    public List<ValidationIssue> evaluate(WorkflowDefinition definition, RuleContext context) {
        List<ValidationIssue> results = new ArrayList<>();
        for (WorkflowDefinition.RuleDefinition def : definition.rules()) {
            BusinessRule rule = rules.get(def.type());
            if (rule == null) {
                throw new IllegalStateException("No implementation for rule type " + def.type());
            }
            RuleOutcome outcome = rule.evaluate(context, JsonParams.of(def.params()));
            results.add(new ValidationIssue(null, ValidationIssue.SOURCE_WORKFLOW, def.type().name(), outcome.field(),
                    outcome.message(), outcome.rejectedValue(), Severity.ERROR, outcome.passed()));
        }
        return results;
    }
}
