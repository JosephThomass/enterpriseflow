package dev.enterpriseflow.core.invoice;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/** The internal, format-independent invoice model every input format is mapped to (module E). */
public record NormalizedInvoice(String invoiceNumber, LocalDate invoiceDate, LocalDate dueDate, String currency,
                                Party supplier, Party customer, List<Line> lines,
                                BigDecimal subtotal, BigDecimal taxAmount, BigDecimal totalAmount) {

    public record Party(String name, String taxId, String email) {
    }

    public record Line(int lineNumber, String description, BigDecimal quantity, BigDecimal unitPrice,
                       BigDecimal taxRate) {

        public BigDecimal lineTotal() {
            if (quantity == null || unitPrice == null) {
                return BigDecimal.ZERO;
            }
            return quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP);
        }
    }
}
