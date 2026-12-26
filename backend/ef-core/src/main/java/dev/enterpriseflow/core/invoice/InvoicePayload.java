package dev.enterpriseflow.core.invoice;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * The external invoice shape, shared by JSON requests, XML uploads and CSV rows after parsing.
 * Bean Validation here catches structural problems synchronously (422); business validation
 * runs later in the worker (ValidationEngine + workflow rules).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record InvoicePayload(
        @NotBlank @Size(max = 60) String invoiceNumber,
        @NotNull LocalDate invoiceDate,
        @NotNull LocalDate dueDate,
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}", message = "must be a 3-letter currency code") String currency,
        @NotNull @Valid PartyPayload supplier,
        @NotNull @Valid PartyPayload customer,
        @NotEmpty @Size(max = 500) @Valid
        @JacksonXmlElementWrapper(localName = "lineItems") @JacksonXmlProperty(localName = "lineItem")
        List<LineItemPayload> lineItems,
        @NotNull @Digits(integer = 17, fraction = 2) BigDecimal subtotal,
        @NotNull @Digits(integer = 17, fraction = 2) BigDecimal taxAmount,
        @NotNull @Digits(integer = 17, fraction = 2) BigDecimal totalAmount) {

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PartyPayload(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 40) String taxId,
            @Email @Size(max = 255) String email) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record LineItemPayload(
            @Size(max = 300) String description,
            @NotNull @Digits(integer = 15, fraction = 4) BigDecimal quantity,
            @NotNull @Digits(integer = 15, fraction = 4) BigDecimal unitPrice,
            @DecimalMin("0") @Digits(integer = 4, fraction = 3) BigDecimal taxRate) {
    }
}
