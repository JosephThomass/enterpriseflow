package dev.enterpriseflow.core.invoice;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "invoices")
public class InvoiceEntity {

    @Id
    private UUID id;

    @Column(name = "client_id", nullable = false)
    private UUID clientId;

    @Column(name = "invoice_number", nullable = false)
    private String invoiceNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_format", nullable = false)
    private SourceFormat sourceFormat;

    @Column(name = "supplier_name")
    private String supplierName;

    @Column(name = "supplier_tax_id")
    private String supplierTaxId;

    @Column(name = "supplier_email")
    private String supplierEmail;

    @Column(name = "customer_name")
    private String customerName;

    @Column(name = "customer_tax_id")
    private String customerTaxId;

    @Column(name = "invoice_date")
    private LocalDate invoiceDate;

    @Column(name = "due_date")
    private LocalDate dueDate;

    private String currency;
    private BigDecimal subtotal;

    @Column(name = "tax_amount")
    private BigDecimal taxAmount;

    @Column(name = "total_amount")
    private BigDecimal totalAmount;

    @Column(name = "raw_file_uri")
    private String rawFileUri;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("lineNumber ASC")
    private List<InvoiceItemEntity> items = new ArrayList<>();

    protected InvoiceEntity() {
    }

    public static InvoiceEntity from(UUID clientId, NormalizedInvoice n, SourceFormat format, String rawFileUri,
                                     Instant now) {
        InvoiceEntity e = new InvoiceEntity();
        e.id = UUID.randomUUID();
        e.clientId = clientId;
        e.invoiceNumber = n.invoiceNumber();
        e.sourceFormat = format;
        e.supplierName = n.supplier().name();
        e.supplierTaxId = n.supplier().taxId();
        e.supplierEmail = n.supplier().email();
        e.customerName = n.customer().name();
        e.customerTaxId = n.customer().taxId();
        e.invoiceDate = n.invoiceDate();
        e.dueDate = n.dueDate();
        e.currency = n.currency();
        e.subtotal = n.subtotal();
        e.taxAmount = n.taxAmount();
        e.totalAmount = n.totalAmount();
        e.rawFileUri = rawFileUri;
        e.createdAt = now;
        n.lines().forEach(line -> e.items.add(new InvoiceItemEntity(e, line)));
        return e;
    }

    public NormalizedInvoice toNormalized() {
        return new NormalizedInvoice(invoiceNumber, invoiceDate, dueDate, currency,
                new NormalizedInvoice.Party(supplierName, supplierTaxId, supplierEmail),
                new NormalizedInvoice.Party(customerName, customerTaxId, null),
                items.stream().map(InvoiceItemEntity::toLine).toList(),
                subtotal, taxAmount, totalAmount);
    }

    public UUID getId() { return id; }
    public UUID getClientId() { return clientId; }
    public String getInvoiceNumber() { return invoiceNumber; }
    public SourceFormat getSourceFormat() { return sourceFormat; }
    public String getSupplierName() { return supplierName; }
    public String getSupplierTaxId() { return supplierTaxId; }
    public String getCustomerName() { return customerName; }
    public LocalDate getInvoiceDate() { return invoiceDate; }
    public LocalDate getDueDate() { return dueDate; }
    public String getCurrency() { return currency; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public BigDecimal getTaxAmount() { return taxAmount; }
    public BigDecimal getSubtotal() { return subtotal; }
    public String getRawFileUri() { return rawFileUri; }
    public Instant getCreatedAt() { return createdAt; }
    public List<InvoiceItemEntity> getItems() { return items; }
}
