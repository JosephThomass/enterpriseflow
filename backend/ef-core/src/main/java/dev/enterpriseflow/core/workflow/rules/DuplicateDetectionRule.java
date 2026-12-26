package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.invoice.InvoiceRepository;
import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;
import org.springframework.stereotype.Component;

/**
 * Exact duplicates (same invoice number) are already rejected at submission. This rule catches the
 * harder case: same supplier and amount within N days but a different invoice number.
 */
@Component
public class DuplicateDetectionRule implements BusinessRule {

    private final InvoiceRepository invoices;

    public DuplicateDetectionRule(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Override
    public RuleType type() {
        return RuleType.DUPLICATE_DETECTION;
    }

    @Override
    public RuleOutcome evaluate(RuleContext ctx, JsonParams params) {
        var inv = ctx.invoice();
        if (inv.supplier() == null || inv.supplier().taxId() == null || inv.totalAmount() == null
                || inv.invoiceDate() == null) {
            return RuleOutcome.pass();
        }
        int days = params.integer("windowDays", 30);
        long matches = invoices.countPossibleDuplicates(ctx.clientId(), ctx.invoiceId(), inv.supplier().taxId(),
                inv.totalAmount(), inv.invoiceDate().minusDays(days), inv.invoiceDate().plusDays(days));
        return matches == 0 ? RuleOutcome.pass()
                : RuleOutcome.fail("invoiceNumber", "possible duplicate: " + matches
                + " invoice(s) from the same supplier with the same amount within " + days + " days", inv.invoiceNumber());
    }
}
