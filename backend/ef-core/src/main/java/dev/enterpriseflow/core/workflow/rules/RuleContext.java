package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import java.util.UUID;

/** What a business rule can see while evaluating one transaction. */
public record RuleContext(UUID clientId, UUID invoiceId, NormalizedInvoice invoice, int retryCount) {
}
