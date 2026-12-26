package dev.enterpriseflow.core.invoice;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "invoice_items")
public class InvoiceItemEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id")
    private InvoiceEntity invoice;

    @Column(name = "line_number", nullable = false)
    private int lineNumber;

    private String description;
    private BigDecimal quantity;

    @Column(name = "unit_price")
    private BigDecimal unitPrice;

    @Column(name = "tax_rate")
    private BigDecimal taxRate;

    @Column(name = "line_total")
    private BigDecimal lineTotal;

    protected InvoiceItemEntity() {
    }

    InvoiceItemEntity(InvoiceEntity invoice, NormalizedInvoice.Line line) {
        this.id = UUID.randomUUID();
        this.invoice = invoice;
        this.lineNumber = line.lineNumber();
        this.description = line.description();
        this.quantity = line.quantity();
        this.unitPrice = line.unitPrice();
        this.taxRate = line.taxRate();
        this.lineTotal = line.lineTotal();
    }

    NormalizedInvoice.Line toLine() {
        return new NormalizedInvoice.Line(lineNumber, description, quantity, unitPrice, taxRate);
    }

    public int getLineNumber() { return lineNumber; }
    public String getDescription() { return description; }
    public BigDecimal getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTaxRate() { return taxRate; }
    public BigDecimal getLineTotal() { return lineTotal; }
}
