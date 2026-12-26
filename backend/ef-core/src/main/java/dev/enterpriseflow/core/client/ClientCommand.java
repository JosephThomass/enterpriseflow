package dev.enterpriseflow.core.client;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/** Fields an admin or manager can set on a client. {@code version} is required for updates (optimistic lock). */
public record ClientCommand(String name, String code, String contactEmail, Set<String> permissions,
                            BigDecimal maxInvoiceAmount, Integer dailyTransactionLimit, Integer rateLimitPerMinute,
                            UUID defaultWorkflowId, ClientStatus status, Long version) {
}
