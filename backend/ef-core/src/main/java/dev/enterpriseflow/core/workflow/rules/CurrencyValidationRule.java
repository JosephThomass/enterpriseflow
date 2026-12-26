package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;
import java.util.List;
import org.springframework.stereotype.Component;

/** Only currencies the business accepts (e.g. INR, USD) may pass. */
@Component
public class CurrencyValidationRule implements BusinessRule {

    @Override
    public RuleType type() {
        return RuleType.CURRENCY_VALIDATION;
    }

    @Override
    public RuleOutcome evaluate(RuleContext ctx, JsonParams params) {
        List<String> allowed = params.strings("allowedCurrencies");
        String currency = ctx.invoice().currency();
        if (!allowed.isEmpty() && (currency == null || !allowed.contains(currency))) {
            return RuleOutcome.fail("currency", "is not accepted by this workflow (allowed: " + allowed + ")", currency);
        }
        return RuleOutcome.pass();
    }
}
