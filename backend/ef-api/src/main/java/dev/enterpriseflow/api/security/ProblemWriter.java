package dev.enterpriseflow.api.security;

import dev.enterpriseflow.core.common.RequestContext;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.slf4j.MDC;

/** Writes an RFC 7807 body from filters, which run before Spring MVC's exception handling. */
public final class ProblemWriter {

    private ProblemWriter() {
    }

    public static void write(HttpServletResponse res, int status, String title, String code, String detail)
            throws IOException {
        res.setStatus(status);
        res.setContentType("application/problem+json");
        String correlationId = MDC.get(RequestContext.CORRELATION_ID);
        res.getWriter().write("{\"status\":" + status
                + ",\"title\":\"" + title + "\""
                + ",\"code\":\"" + code + "\""
                + ",\"detail\":\"" + detail.replace("\"", "'") + "\""
                + ",\"correlationId\":" + (correlationId == null ? "null" : "\"" + correlationId + "\"")
                + ",\"timestamp\":\"" + Instant.now() + "\"}");
    }
}
