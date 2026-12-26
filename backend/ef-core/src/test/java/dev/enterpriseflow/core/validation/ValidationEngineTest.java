package dev.enterpriseflow.core.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ValidationEngineTest {

    private final ValidationEngine engine = new ValidationEngine(mock(ValidationRuleRepository.class),
            Clock.fixed(Instant.parse("2026-12-24T00:00:00Z"), ZoneOffset.UTC));

    private static NormalizedInvoice invoice(BigDecimal subtotal, BigDecimal tax, BigDecimal total, String currency,
                                             LocalDate invoiceDate, LocalDate dueDate) {
        return new NormalizedInvoice("INV-2026-001", invoiceDate, dueDate, currency,
                new NormalizedInvoice.Party("Acme", "32AAACA1234A1Z5", null),
                new NormalizedInvoice.Party("Kerala Traders", null, null),
                List.of(new NormalizedInvoice.Line(1, "Bolts", new BigDecimal("10"), new BigDecimal("12.50"), new BigDecimal("18"))),
                subtotal, tax, total);
    }

    private static NormalizedInvoice valid() {
        return invoice(new BigDecimal("125.00"), new BigDecimal("22.50"), new BigDecimal("147.50"), "INR",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
    }

    private static ValidationRuleEntity rule(String code, String params, Severity severity) throws Exception {
        var ctor = ValidationRuleEntity.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        ValidationRuleEntity r = ctor.newInstance();
        set(r, "id", UUID.randomUUID());
        set(r, "code", code);
        set(r, "name", code);
        r.configure(true, severity, params);
        return r;
    }

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }

    @Test
    void validInvoicePassesAllArithmeticChecks() throws Exception {
        for (String code : List.of("LINE_TOTALS_MATCH_SUBTOTAL", "TOTAL_EQUALS_SUBTOTAL_PLUS_TAX",
                "DUE_DATE_AFTER_INVOICE_DATE", "CURRENCY_ISO_CODE", "NON_NEGATIVE_AMOUNTS", "SUPPLIER_DETAILS")) {
            assertThat(engine.check(rule(code, "{}", Severity.ERROR), valid()))
                    .as(code).allMatch(ValidationIssue::passed);
        }
    }

    @Test
    void inconsistentTotalFailsWithFieldLevelMessage() throws Exception {
        NormalizedInvoice bad = invoice(new BigDecimal("125.00"), new BigDecimal("22.50"), new BigDecimal("150.00"),
                "INR", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        List<ValidationIssue> result = engine.check(rule("TOTAL_EQUALS_SUBTOTAL_PLUS_TAX", "{\"tolerance\":0.01}",
                Severity.ERROR), bad);

        assertThat(result).singleElement().satisfies(i -> {
            assertThat(i.passed()).isFalse();
            assertThat(i.field()).isEqualTo("totalAmount");
            assertThat(i.isBlocking()).isTrue();
        });
    }

    @Test
    void unknownCurrencyAndBackwardsDatesFail() throws Exception {
        NormalizedInvoice bad = invoice(new BigDecimal("125.00"), new BigDecimal("22.50"), new BigDecimal("147.50"),
                "XYZ", LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 1));

        assertThat(engine.check(rule("CURRENCY_ISO_CODE", "{}", Severity.ERROR), bad)).noneMatch(ValidationIssue::passed);
        assertThat(engine.check(rule("DUE_DATE_AFTER_INVOICE_DATE", "{}", Severity.ERROR), bad))
                .noneMatch(ValidationIssue::passed);
    }

    @Test
    void warningFailuresAreRecordedButDoNotBlock() throws Exception {
        List<ValidationIssue> result = engine.check(rule("TAX_RATE_RANGE", "{\"maxRate\":5}", Severity.WARNING), valid());

        assertThat(result).singleElement().satisfies(i -> {
            assertThat(i.passed()).isFalse();
            assertThat(i.isBlocking()).isFalse();
        });
    }
}
