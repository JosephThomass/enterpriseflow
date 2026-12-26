package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/** Fails invoices above {@code maxAmount}: they need manual approval outside straight-through processing. */
@Component
public class AmountThresholdRule implements BusinessRule {

    @Override
    public RuleType type() {
        return RuleType.AMOUNT_THRESHOLD;
    }

    @Override
    public RuleOutcome evaluate(RuleContext ctx, JsonParams params) {
        BigDecimal max = params.decimal("maxAmount", new BigDecimal("1000000"));
        BigDecimal total = ctx.invoice().totalAmount();
        if (total != null && total.compareTo(max) > 0) {
            return RuleOutcome.fail("totalAmount", "exceeds the workflow threshold of " + max.toPlainString(), total);
        }
        return RuleOutcome.pass();
    }
}
