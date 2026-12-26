package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

/** Fields that are optional in the API but required by this workflow, e.g. supplier.email. */
@Component
public class MandatoryFieldsRule implements BusinessRule {

    @Override
    public RuleType type() {
        return RuleType.MANDATORY_FIELDS;
    }

    @Override
    public RuleOutcome evaluate(RuleContext ctx, JsonParams params) {
        List<String> missing = new ArrayList<>();
        for (String field : params.strings("fields")) {
            Object value = read(ctx.invoice(), field);
            if (value == null || value.toString().isBlank()) {
                missing.add(field);
            }
        }
        return missing.isEmpty() ? RuleOutcome.pass()
                : RuleOutcome.fail(missing.get(0), "required by workflow: " + String.join(", ", missing), null);
    }

    static Object read(NormalizedInvoice inv, String field) {
        return switch (field) {
            case "invoiceNumber" -> inv.invoiceNumber();
            case "invoiceDate" -> inv.invoiceDate();
            case "dueDate" -> inv.dueDate();
            case "currency" -> inv.currency();
            case "supplier.name" -> inv.supplier() == null ? null : inv.supplier().name();
            case "supplier.taxId" -> inv.supplier() == null ? null : inv.supplier().taxId();
            case "supplier.email" -> inv.supplier() == null ? null : inv.supplier().email();
            case "customer.name" -> inv.customer() == null ? null : inv.customer().name();
            case "customer.taxId" -> inv.customer() == null ? null : inv.customer().taxId();
            case "taxAmount" -> inv.taxAmount();
            case "totalAmount" -> inv.totalAmount();
            default -> throw new IllegalArgumentException("Unknown field in MANDATORY_FIELDS: " + field);
        };
    }
}
