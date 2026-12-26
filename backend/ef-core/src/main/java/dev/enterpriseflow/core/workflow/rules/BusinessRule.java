package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;

/** Strategy for one predefined rule type. Implementations are Spring beans, looked up by {@link #type()}. */
public interface BusinessRule {

    RuleType type();

    RuleOutcome evaluate(RuleContext context, JsonParams params);
}
