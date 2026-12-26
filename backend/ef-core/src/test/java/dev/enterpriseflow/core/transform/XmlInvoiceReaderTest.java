package dev.enterpriseflow.core.transform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.enterpriseflow.core.invoice.InvoicePayload;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class XmlInvoiceReaderTest {

    private final XmlInvoiceReader reader = new XmlInvoiceReader();

    private static final String INVOICE = """
            <invoice>
              <invoiceNumber>INV-1</invoiceNumber>
              <invoiceDate>2026-12-01</invoiceDate>
              <dueDate>2026-12-31</dueDate>
              <currency>INR</currency>
              <supplier><name>Acme</name><taxId>32AAACA1234A1Z5</taxId></supplier>
              <customer><name>Kerala Traders</name></customer>
              <lineItems>
                <lineItem><description>Bolts</description><quantity>10</quantity><unitPrice>12.50</unitPrice><taxRate>18</taxRate></lineItem>
                <lineItem><description>Nuts</description><quantity>5</quantity><unitPrice>2</unitPrice><taxRate>18</taxRate></lineItem>
              </lineItems>
              <subtotal>135.00</subtotal><taxAmount>24.30</taxAmount><totalAmount>159.30</totalAmount>
            </invoice>
            """;

    @Test
    void readsSingleInvoiceWithLineItems() {
        List<InvoicePayload> result = reader.read(INVOICE.getBytes(StandardCharsets.UTF_8));

        assertThat(result).hasSize(1);
        InvoicePayload p = result.get(0);
        assertThat(p.invoiceNumber()).isEqualTo("INV-1");
        assertThat(p.invoiceDate()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(p.lineItems()).hasSize(2);
        assertThat(p.totalAmount()).isEqualByComparingTo(new BigDecimal("159.30"));
    }

    @Test
    void readsWrappedInvoicesDocument() {
        String doc = "<?xml version=\"1.0\"?><invoices>" + INVOICE + INVOICE.replace("INV-1", "INV-2") + "</invoices>";

        assertThat(reader.read(doc.getBytes(StandardCharsets.UTF_8)))
                .extracting(InvoicePayload::invoiceNumber).containsExactly("INV-1", "INV-2");
    }

    @Test
    void rejectsExternalEntityAttack() {
        String xxe = "<?xml version=\"1.0\"?><!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>"
                + "<invoice><invoiceNumber>&e;</invoiceNumber></invoice>";

        assertThatThrownBy(() -> reader.read(xxe.getBytes(StandardCharsets.UTF_8))).isInstanceOf(ParseException.class);
    }

    @Test
    void rejectsMalformedXml() {
        assertThatThrownBy(() -> reader.read("<invoice><oops>".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ParseException.class);
    }
}
