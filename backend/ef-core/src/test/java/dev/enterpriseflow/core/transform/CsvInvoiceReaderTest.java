package dev.enterpriseflow.core.transform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CsvInvoiceReaderTest {

    private static final String HEADER = String.join(",", CsvInvoiceReader.COLUMNS) + "\n";

    private final CsvInvoiceReader reader = new CsvInvoiceReader();

    @Test
    void groupsRowsWithSameInvoiceNumberIntoOneInvoice() {
        String csv = HEADER
                + "INV-1,2026-12-01,2026-12-31,INR,Acme,32AAACA1234A1Z5,a@acme.example,Kerala Traders,,Bolts,10,12.50,18,135.00,24.30,159.30\n"
                + "INV-1,2026-12-01,2026-12-31,INR,Acme,32AAACA1234A1Z5,a@acme.example,Kerala Traders,,Nuts,5,2,18,135.00,24.30,159.30\n"
                + "INV-2,2026-12-02,2026-12-31,INR,Acme,32AAACA1234A1Z5,,Kerala Traders,,Washers,1,100,18,100,18,118\n";

        CsvInvoiceReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.errors()).isEmpty();
        assertThat(result.invoices()).hasSize(2);
        assertThat(result.invoices().get(0).payload().lineItems()).hasSize(2);
        assertThat(result.invoices().get(0).firstRow()).isEqualTo(2);
    }

    @Test
    void badNumberBecomesRowErrorWithoutStoppingOtherInvoices() {
        String csv = HEADER
                + "INV-1,2026-12-01,2026-12-31,INR,Acme,32AAACA1234A1Z5,,K,,Bolts,ten,12.50,18,135,24.3,159.3\n"
                + "INV-2,2026-12-02,2026-12-31,INR,Acme,32AAACA1234A1Z5,,K,,Washers,1,100,18,100,18,118\n";

        CsvInvoiceReader.Result result = reader.read(csv.getBytes(StandardCharsets.UTF_8));

        assertThat(result.invoices()).hasSize(1);
        assertThat(result.errors()).singleElement().satisfies(e -> {
            assertThat(e.invoiceNumber()).isEqualTo("INV-1");
            assertThat(e.message()).contains("quantity");
        });
    }

    @Test
    void missingColumnsAreRejected() {
        assertThatThrownBy(() -> reader.read("invoiceNumber,currency\nINV-1,INR\n".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(ParseException.class)
                .hasMessageContaining("invoiceDate");
    }
}
