package dev.enterpriseflow.core.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

public record ClientView(UUID id, String name, String code, String contactEmail, ClientStatus status,
                         Set<String> permissions, BigDecimal maxInvoiceAmount, Integer dailyTransactionLimit,
                         int rateLimitPerMinute, UUID defaultWorkflowId, Instant createdAt, long version) {

    public static ClientView of(BusinessClientEntity c) {
        return new ClientView(c.getId(), c.getName(), c.getCode(), c.getContactEmail(), c.getStatus(),
                c.getPermissions().stream().map(Enum::name).collect(Collectors.toCollection(TreeSet::new)),
                c.getMaxInvoiceAmount(), c.getDailyTransactionLimit(), c.getRateLimitPerMinute(),
                c.getDefaultWorkflowId(), c.getCreatedAt(), c.getVersion());
    }
}
