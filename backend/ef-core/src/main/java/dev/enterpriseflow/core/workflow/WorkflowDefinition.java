package dev.enterpriseflow.core.workflow;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.enterpriseflow.core.common.InvalidRequestException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parsed workflow configuration: ordered business rules plus validation rules this workflow turns off. */
public record WorkflowDefinition(List<RuleDefinition> rules, Set<String> disabledValidationRules) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public record RuleDefinition(RuleType type, Map<String, Object> params) {
    }

    public record ValidationConfig(List<String> disabledValidationRules) {
    }

    public static WorkflowDefinition parse(String rulesJson, String validationConfigJson) {
        try {
            List<RuleDefinition> rules = MAPPER.readValue(rulesJson, new TypeReference<List<RuleDefinition>>() { });
            ValidationConfig config = validationConfigJson == null || validationConfigJson.isBlank()
                    ? new ValidationConfig(List.of())
                    : MAPPER.readValue(validationConfigJson, ValidationConfig.class);
            Set<String> disabled = new LinkedHashSet<>(
                    config.disabledValidationRules() == null ? List.of() : config.disabledValidationRules());
            return new WorkflowDefinition(rules.stream()
                    .map(r -> new RuleDefinition(r.type(), r.params() == null ? Map.of() : r.params())).toList(),
                    disabled);
        } catch (Exception e) {
            throw new InvalidRequestException("INVALID_WORKFLOW_CONFIG", "Workflow configuration is not valid: "
                    + e.getMessage(), "rules");
        }
    }

    public String rulesJson() {
        return write(rules);
    }

    public String validationConfigJson() {
        return write(new ValidationConfig(List.copyOf(disabledValidationRules)));
    }

    private static String write(Object value) {
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
