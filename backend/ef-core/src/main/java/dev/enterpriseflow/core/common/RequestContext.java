package dev.enterpriseflow.core.common;

import org.slf4j.MDC;

/**
 * Per-request values the web layer puts in the logging MDC (see CorrelationIdFilter in ef-api).
 * Core services read them for audit records without depending on the servlet API.
 */
public final class RequestContext {

    public static final String CORRELATION_ID = "correlationId";
    public static final String CLIENT_IP = "clientIp";

    private RequestContext() {
    }

    public static String correlationId() {
        return MDC.get(CORRELATION_ID);
    }

    public static String clientIp() {
        return MDC.get(CLIENT_IP);
    }
}
