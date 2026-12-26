package dev.enterpriseflow.core.transform;

import dev.enterpriseflow.core.invoice.InvoicePayload;
import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** InvoicePayload (from JSON, XML or CSV) to NormalizedInvoice: trims text, upper-cases codes, numbers lines. */
@Component
public class PayloadMapper {

    public NormalizedInvoice toNormalized(InvoicePayload p) {
        List<NormalizedInvoice.Line> lines = new ArrayList<>();
        for (int i = 0; i < p.lineItems().size(); i++) {
            InvoicePayload.LineItemPayload li = p.lineItems().get(i);
            lines.add(new NormalizedInvoice.Line(i + 1, trim(li.description()), li.quantity(), li.unitPrice(),
                    li.taxRate()));
        }
        return new NormalizedInvoice(
                p.invoiceNumber().trim(),
                p.invoiceDate(),
                p.dueDate(),
                p.currency().trim().toUpperCase(Locale.ROOT),
                party(p.supplier()),
                party(p.customer()),
                List.copyOf(lines),
                p.subtotal(),
                p.taxAmount(),
                p.totalAmount());
    }

    private static NormalizedInvoice.Party party(InvoicePayload.PartyPayload party) {
        String taxId = trim(party.taxId());
        return new NormalizedInvoice.Party(trim(party.name()),
                taxId == null ? null : taxId.toUpperCase(Locale.ROOT), trim(party.email()));
    }

    private static String trim(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
