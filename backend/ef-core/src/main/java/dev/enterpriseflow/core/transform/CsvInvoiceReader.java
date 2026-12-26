package dev.enterpriseflow.core.transform;

import dev.enterpriseflow.core.invoice.InvoicePayload;
import java.io.IOException;
import java.io.StringReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.springframework.stereotype.Component;

/**
 * Bulk CSV: one row per line item; rows sharing an invoiceNumber form one invoice and the invoice-level
 * columns are taken from its first row. Row-level problems are returned, not thrown, so the good
 * invoices in a file are still accepted.
 */
@Component
public class CsvInvoiceReader {

    public static final List<String> COLUMNS = List.of("invoiceNumber", "invoiceDate", "dueDate", "currency",
            "supplierName", "supplierTaxId", "supplierEmail", "customerName", "customerTaxId",
            "lineDescription", "quantity", "unitPrice", "taxRate", "subtotal", "taxAmount", "totalAmount");

    private static final int MAX_ROWS = 5000;

    public record ParsedInvoice(int firstRow, InvoicePayload payload) {
    }

    public record RowError(int row, String invoiceNumber, String message) {
    }

    public record Result(List<ParsedInvoice> invoices, List<RowError> errors) {
    }

    public Result read(byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true)
                .setTrim(true).setIgnoreEmptyLines(true).build();
        Map<String, List<CSVRecord>> grouped = new LinkedHashMap<>();
        List<RowError> errors = new ArrayList<>();
        try (CSVParser parser = format.parse(new StringReader(text))) {
            Set<String> header = parser.getHeaderMap().keySet();
            List<String> missing = COLUMNS.stream().filter(c -> !header.contains(c)).toList();
            if (!missing.isEmpty()) {
                throw new ParseException("CSV header is missing columns: " + String.join(", ", missing));
            }
            int rows = 0;
            for (CSVRecord record : parser) {
                if (++rows > MAX_ROWS) {
                    throw new ParseException("CSV has more than " + MAX_ROWS + " rows");
                }
                String number = record.get("invoiceNumber");
                if (number == null || number.isBlank()) {
                    errors.add(new RowError(rowOf(record), null, "invoiceNumber is empty"));
                    continue;
                }
                grouped.computeIfAbsent(number, k -> new ArrayList<>()).add(record);
            }
        } catch (IOException | IllegalStateException | IllegalArgumentException e) {
            throw new ParseException("Malformed CSV: " + e.getMessage());
        }

        List<ParsedInvoice> invoices = new ArrayList<>();
        grouped.forEach((number, records) -> {
            CSVRecord first = records.get(0);
            try {
                List<InvoicePayload.LineItemPayload> lines = new ArrayList<>();
                for (CSVRecord r : records) {
                    lines.add(new InvoicePayload.LineItemPayload(blank(r.get("lineDescription")),
                            decimal(r, "quantity"), decimal(r, "unitPrice"), decimal(r, "taxRate")));
                }
                InvoicePayload payload = new InvoicePayload(number,
                        date(first, "invoiceDate"), date(first, "dueDate"), blank(first.get("currency")),
                        new InvoicePayload.PartyPayload(blank(first.get("supplierName")),
                                blank(first.get("supplierTaxId")), blank(first.get("supplierEmail"))),
                        new InvoicePayload.PartyPayload(blank(first.get("customerName")),
                                blank(first.get("customerTaxId")), null),
                        lines, decimal(first, "subtotal"), decimal(first, "taxAmount"), decimal(first, "totalAmount"));
                invoices.add(new ParsedInvoice(rowOf(first), payload));
            } catch (IllegalArgumentException e) {
                errors.add(new RowError(rowOf(first), number, e.getMessage()));
            }
        });
        return new Result(invoices, errors);
    }

    private static int rowOf(CSVRecord r) {
        return (int) r.getRecordNumber() + 1; // +1 for the header line
    }

    private static String blank(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static BigDecimal decimal(CSVRecord r, String column) {
        String v = blank(r.get(column));
        if (v == null) {
            return null;
        }
        try {
            return new BigDecimal(v);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(column + " is not a number: '" + v + "' (row " + rowOf(r) + ")");
        }
    }

    private static LocalDate date(CSVRecord r, String column) {
        String v = blank(r.get(column));
        if (v == null) {
            return null;
        }
        try {
            return LocalDate.parse(v);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(column + " must be YYYY-MM-DD: '" + v + "' (row " + rowOf(r) + ")");
        }
    }
}
