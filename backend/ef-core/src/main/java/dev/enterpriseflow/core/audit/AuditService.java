package dev.enterpriseflow.core.audit;

import dev.enterpriseflow.core.common.RequestContext;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit records in the caller's transaction, so an audited change and its audit row
 * are committed (or rolled back) together.
 */
@Service
public class AuditService {

    public static final String ACTOR_USER = "USER";
    public static final String ACTOR_CLIENT = "CLIENT";
    public static final String ACTOR_SYSTEM = "SYSTEM";

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void record(UUID actorUserId, String actorType, String action,
                       String entityType, Object entityId, String details) {
        repository.save(new AuditLogEntity(
                actorUserId,
                actorType,
                action,
                entityType,
                entityId == null ? null : entityId.toString(),
                details,
                RequestContext.clientIp(),
                RequestContext.correlationId(),
                Instant.now(clock)));
    }

    @Transactional
    public void recordUserAction(UUID actorUserId, String action, String entityType, Object entityId, String details) {
        record(actorUserId, actorUserId == null ? ACTOR_SYSTEM : ACTOR_USER, action, entityType, entityId, details);
    }
}
