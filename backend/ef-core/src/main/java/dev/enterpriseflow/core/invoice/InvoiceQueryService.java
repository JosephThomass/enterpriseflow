package dev.enterpriseflow.core.invoice;

import dev.enterpriseflow.core.common.NotFoundException;
import dev.enterpriseflow.core.common.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvoiceQueryService {

    public record Filter(UUID clientId, String invoiceNumber, LocalDate from, LocalDate to, String currency) {
    }

    public record InvoiceRow(UUID id, UUID clientId, String invoiceNumber, String sourceFormat, String supplierName,
                             String customerName, LocalDate invoiceDate, LocalDate dueDate, String currency,
                             BigDecimal totalAmount, Instant createdAt) {
    }

    public record LineView(int lineNumber, String description, BigDecimal quantity, BigDecimal unitPrice,
                           BigDecimal taxRate, BigDecimal lineTotal) {
    }

    public record InvoiceDetail(InvoiceRow invoice, String supplierTaxId, String customerTaxId, BigDecimal subtotal,
                                BigDecimal taxAmount, List<LineView> lines, NormalizedInvoice normalized) {
    }

    private final InvoiceRepository invoices;

    public InvoiceQueryService(InvoiceRepository invoices) {
        this.invoices = invoices;
    }

    @Transactional(readOnly = true)
    public PageResponse<InvoiceRow> search(Filter f, Pageable pageable) {
        Specification<InvoiceEntity> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.clientId() != null) {
                p.add(cb.equal(root.get("clientId"), f.clientId()));
            }
            if (f.invoiceNumber() != null && !f.invoiceNumber().isBlank()) {
                p.add(cb.like(cb.lower(root.get("invoiceNumber")), "%" + f.invoiceNumber().toLowerCase() + "%"));
            }
            if (f.from() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("invoiceDate"), f.from()));
            }
            if (f.to() != null) {
                p.add(cb.lessThanOrEqualTo(root.get("invoiceDate"), f.to()));
            }
            if (f.currency() != null && !f.currency().isBlank()) {
                p.add(cb.equal(root.get("currency"), f.currency().toUpperCase()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        return PageResponse.from(invoices.findAll(spec, pageable), InvoiceQueryService::row);
    }

    @Transactional(readOnly = true)
    public InvoiceDetail detail(UUID id, UUID restrictToClient) {
        InvoiceEntity e = invoices.findWithItems(id)
                .filter(i -> restrictToClient == null || i.getClientId().equals(restrictToClient))
                .orElseThrow(() -> new NotFoundException("Invoice", id));
        return new InvoiceDetail(row(e), e.getSupplierTaxId(), e.toNormalized().customer().taxId(), e.getSubtotal(),
                e.getTaxAmount(),
                e.getItems().stream().map(it -> new LineView(it.getLineNumber(), it.getDescription(), it.getQuantity(),
                        it.getUnitPrice(), it.getTaxRate(), it.getLineTotal())).toList(),
                e.toNormalized());
    }

    private static InvoiceRow row(InvoiceEntity e) {
        return new InvoiceRow(e.getId(), e.getClientId(), e.getInvoiceNumber(), e.getSourceFormat().name(),
                e.getSupplierName(), e.getCustomerName(), e.getInvoiceDate(), e.getDueDate(), e.getCurrency(),
                e.getTotalAmount(), e.getCreatedAt());
    }
}
