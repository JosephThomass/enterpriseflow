package dev.enterpriseflow.core.workflow.rules;

import dev.enterpriseflow.core.processing.TransientProcessingException;
import dev.enterpriseflow.core.validation.JsonParams;
import dev.enterpriseflow.core.workflow.RuleType;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Checks the supplier's GSTIN format and a block list.
 *
 * <p>Demo fault injection: tax IDs listed in {@code ef.demo.transient-failure-tax-ids} simulate a
 * supplier-registry timeout on their first two attempts, so retries and backoff can be demonstrated.
 * The list is empty unless configured, and it is documented in the README.
 */
@Component
public class SupplierVerificationRule implements BusinessRule {

    private static final Pattern GSTIN = Pattern.compile("^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z]$");

    private final List<String> transientFailureTaxIds;

    public SupplierVerificationRule(@Value("${ef.demo.transient-failure-tax-ids:}") List<String> transientFailureTaxIds) {
        this.transientFailureTaxIds = transientFailureTaxIds;
    }

    @Override
    public RuleType type() {
        return RuleType.SUPPLIER_VERIFICATION;
    }

    @Override
    public RuleOutcome evaluate(RuleContext ctx, JsonParams params) {
        String taxId = ctx.invoice().supplier() == null ? null : ctx.invoice().supplier().taxId();
        if (taxId != null && transientFailureTaxIds.contains(taxId) && ctx.retryCount() < 2) {
            throw new TransientProcessingException("Supplier registry timed out (simulated for demo)");
        }
        if (taxId == null) {
            return RuleOutcome.fail("supplier.taxId", "is required for supplier verification", null);
        }
        if (params.bool("requireGstinFormat", true) && !GSTIN.matcher(taxId).matches()) {
            return RuleOutcome.fail("supplier.taxId", "is not a valid GSTIN", taxId);
        }
        if (params.strings("blockedTaxIds").contains(taxId)) {
            return RuleOutcome.fail("supplier.taxId", "supplier is on the block list", taxId);
        }
        return RuleOutcome.pass();
    }
}
