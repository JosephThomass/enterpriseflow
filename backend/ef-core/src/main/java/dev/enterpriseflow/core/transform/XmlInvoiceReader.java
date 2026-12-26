package dev.enterpriseflow.core.transform;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.dataformat.xml.JacksonXmlModule;
import com.fasterxml.jackson.dataformat.xml.XmlFactory;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import dev.enterpriseflow.core.invoice.InvoicePayload;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import javax.xml.stream.XMLInputFactory;
import org.springframework.stereotype.Component;

/**
 * Reads {@code <invoices><invoice>…</invoice></invoices>} or a single {@code <invoice>} root.
 * DTDs and external entities are disabled, which blocks XXE attacks (SEC-5).
 */
@Component
public class XmlInvoiceReader {

    public record InvoicesDocument(
            @JacksonXmlElementWrapper(useWrapping = false)
            @JacksonXmlProperty(localName = "invoice")
            List<InvoicePayload> invoice) {
    }

    private final XmlMapper mapper;

    public XmlInvoiceReader() {
        XMLInputFactory input = XMLInputFactory.newFactory();
        input.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        input.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        JacksonXmlModule module = new JacksonXmlModule();
        module.setDefaultUseWrapper(true);
        this.mapper = new XmlMapper(new XmlFactory(input), module);
        this.mapper.registerModule(new JavaTimeModule());
        this.mapper.disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public List<InvoicePayload> read(byte[] content) {
        String text = new String(content, StandardCharsets.UTF_8);
        if (text.contains("<!DOCTYPE") || text.contains("<!ENTITY")) {
            throw new ParseException("DOCTYPE and ENTITY declarations are not allowed");
        }
        try {
            if (rootIsInvoices(text)) {
                InvoicesDocument doc = mapper.readValue(content, InvoicesDocument.class);
                if (doc.invoice() == null || doc.invoice().isEmpty()) {
                    throw new ParseException("The XML file contains no <invoice> elements");
                }
                return doc.invoice();
            }
            return List.of(mapper.readValue(content, InvoicePayload.class));
        } catch (IOException e) {
            throw new ParseException("Malformed invoice XML: " + firstLine(e.getMessage()));
        }
    }

    private static boolean rootIsInvoices(String text) {
        int i = 0;
        while (true) {
            i = text.indexOf('<', i);
            if (i < 0 || i + 1 >= text.length()) {
                return false;
            }
            char next = text.charAt(i + 1);
            if (next == '?' || next == '!') {
                i++;
                continue;
            }
            return text.startsWith("invoices", i + 1);
        }
    }

    private static String firstLine(String message) {
        if (message == null) {
            return "unknown error";
        }
        int nl = message.indexOf('\n');
        return nl > 0 ? message.substring(0, nl) : message;
    }
}
