package dev.enterpriseflow.core.validation;

import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Currency;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs every enabled validation rule against an invoice (module D). Each rule produces a pass or a
 * field-level failure; ERROR failures block processing, WARNING failures are recorded only.
 */
@Service
public class ValidationEngine {

    private final ValidationRuleRepository rules;
    private final Clock clock;

    public ValidationEngine(ValidationRuleRepository rules, Clock clock) {
        this.rules = rules;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ValidationIssue> validate(NormalizedInvoice invoice, Set<String> disabledCodes) {
        List<ValidationIssue> results = new ArrayList<>();
        for (ValidationRuleEntity rule : rules.findByEnabledTrueOrderByCodeAsc()) {
            if (disabledCodes.contains(rule.getCode())) {
                continue;
            }
            results.addAll(check(rule, invoice));
        }
        return results;
    }

    List<ValidationIssue> check(ValidationRuleEntity rule, NormalizedInvoice inv) {
        JsonParams p = JsonParams.parse(rule.getParams());
        List<Failure> failures = new ArrayList<>();
        switch (rule.getCode()) {
            case "INVOICE_NUMBER_FORMAT" -> {
                String pattern = p.string("pattern", "^[A-Za-z0-9/_-]{3,40}$");
                if (inv.invoiceNumber() == null || !Pattern.compile(pattern).matcher(inv.invoiceNumber()).matches()) {
                    failures.add(new Failure("invoiceNumber", "must match " + pattern, inv.invoiceNumber()));
                }
            }
            case "INVOICE_DATE_NOT_FUTURE" -> {
                LocalDate limit = LocalDate.now(clock).plusDays(p.integer("maxDaysAhead", 3));
                if (inv.invoiceDate() != null && inv.invoiceDate().isAfter(limit)) {
                    failures.add(new Failure("invoiceDate", "is too far in the future", str(inv.invoiceDate())));
                }
            }
            case "DUE_DATE_AFTER_INVOICE_DATE" -> {
                if (inv.invoiceDate() != null && inv.dueDate() != null && inv.dueDate().isBefore(inv.invoiceDate())) {
                    failures.add(new Failure("dueDate", "must not be before the invoice date", str(inv.dueDate())));
                }
            }
            case "CURRENCY_ISO_CODE" -> {
                if (!isIsoCurrency(inv.currency())) {
                    failures.add(new Failure("currency", "is not a valid ISO 4217 code", inv.currency()));
                }
            }
            case "SUPPLIER_DETAILS" -> {
                if (inv.supplier() == null || blank(inv.supplier().name())) {
                    failures.add(new Failure("supplier.name", "is required", null));
                }
                if (inv.supplier() == null || blank(inv.supplier().taxId())) {
                    failures.add(new Failure("supplier.taxId", "is required", null));
                }
            }
            case "CUSTOMER_DETAILS" -> {
                if (inv.customer() == null || blank(inv.customer().name())) {
                    failures.add(new Failure("customer.name", "is required", null));
                }
            }
            case "LINE_ITEMS_PRESENT" -> {
                if (inv.lines() == null || inv.lines().isEmpty()) {
                    failures.add(new Failure("lineItems", "must contain at least one line", null));
                }
            }
            case "NON_NEGATIVE_AMOUNTS" -> {
                negative(failures, "subtotal", inv.subtotal());
                negative(failures, "taxAmount", inv.taxAmount());
                negative(failures, "totalAmount", inv.totalAmount());
                for (NormalizedInvoice.Line l : inv.lines()) {
                    negative(failures, "lineItems[" + (l.lineNumber() - 1) + "].quantity", l.quantity());
                    negative(failures, "lineItems[" + (l.lineNumber() - 1) + "].unitPrice", l.unitPrice());
                }
            }
            case "LINE_TOTALS_MATCH_SUBTOTAL" -> {
                BigDecimal sum = inv.lines().stream().map(NormalizedInvoice.Line::lineTotal)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (inv.subtotal() != null && differs(sum, inv.subtotal(), p.decimal("tolerance", new BigDecimal("0.01")))) {
                    failures.add(new Failure("subtotal", "does not equal the sum of line totals (" + sum + ")", str(inv.subtotal())));
                }
            }
            case "TOTAL_EQUALS_SUBTOTAL_PLUS_TAX" -> {
                if (inv.subtotal() != null && inv.taxAmount() != null && inv.totalAmount() != null
                        && differs(inv.subtotal().add(inv.taxAmount()), inv.totalAmount(),
                        p.decimal("tolerance", new BigDecimal("0.01")))) {
                    failures.add(new Failure("totalAmount", "must equal subtotal + taxAmount ("
                            + inv.subtotal().add(inv.taxAmount()) + ")", str(inv.totalAmount())));
                }
            }
            case "TAX_RATE_RANGE" -> {
                BigDecimal max = p.decimal("maxRate", new BigDecimal("40"));
                for (NormalizedInvoice.Line l : inv.lines()) {
                    if (l.taxRate() != null && (l.taxRate().signum() < 0 || l.taxRate().compareTo(max) > 0)) {
                        failures.add(new Failure("lineItems[" + (l.lineNumber() - 1) + "].taxRate",
                                "must be between 0 and " + max, str(l.taxRate())));
                    }
                }
            }
            default -> { /* unknown code: rule row exists but no implementation; treat as pass */ }
        }
        if (failures.isEmpty()) {
            return List.of(new ValidationIssue(rule.getId(), ValidationIssue.SOURCE_VALIDATION, rule.getCode(),
                    rule.getField(), null, null, rule.getSeverity(), true));
        }
        return failures.stream().map(f -> new ValidationIssue(rule.getId(), ValidationIssue.SOURCE_VALIDATION,
                rule.getCode(), f.field(), f.message(), truncate(f.rejected()), rule.getSeverity(), false)).toList();
    }

    private record Failure(String field, String message, String rejected) {
    }

    private static void negative(List<Failure> failures, String field, BigDecimal value) {
        if (value != null && value.signum() < 0) {
            failures.add(new Failure(field, "must not be negative", value.toPlainString()));
        }
    }

    private static boolean differs(BigDecimal a, BigDecimal b, BigDecimal tolerance) {
        return a.subtract(b).abs().compareTo(tolerance) > 0;
    }

    private static boolean isIsoCurrency(String code) {
        if (code == null || code.length() != 3) {
            return false;
        }
        try {
            Currency.getInstance(code);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static String str(Object o) {
        return o == null ? null : o.toString();
    }

    private static String truncate(String s) {
        return s != null && s.length() > 200 ? s.substring(0, 200) : s;
    }
}
