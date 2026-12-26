package dev.enterpriseflow.core.transform;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dev.enterpriseflow.core.invoice.NormalizedInvoice;
import org.springframework.stereotype.Component;

/** NormalizedInvoice to XML output (XFORM-2). JSON output is done by Spring MVC's Jackson converter. */
@Component
public class InvoiceWriter {

    private final XmlMapper xml;

    public InvoiceWriter() {
        this.xml = new XmlMapper();
        this.xml.registerModule(new JavaTimeModule());
        this.xml.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        this.xml.enable(SerializationFeature.INDENT_OUTPUT);
    }

    public String toXml(NormalizedInvoice invoice) {
        try {
            return xml.writer().withRootName("invoice").writeValueAsString(invoice);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Could not write invoice XML", e);
        }
    }
}
