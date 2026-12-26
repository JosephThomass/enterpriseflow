package dev.enterpriseflow.core.audit;

import dev.enterpriseflow.core.common.PageResponse;
import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditQueryService {

    public record Filter(UUID actorUserId, String action, String entityType, Instant from, Instant to) {
    }

    public record AuditView(UUID id, UUID actorUserId, String actorType, String action, String entityType,
                            String entityId, String details, String ipAddress, String correlationId,
                            Instant occurredAt) {
    }

    private final AuditLogRepository repository;

    public AuditQueryService(AuditLogRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditView> search(Filter f, Pageable pageable) {
        Specification<AuditLogEntity> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (f.actorUserId() != null) {
                p.add(cb.equal(root.get("actorUserId"), f.actorUserId()));
            }
            if (f.action() != null && !f.action().isBlank()) {
                p.add(cb.like(root.get("action"), "%" + f.action().trim().toUpperCase() + "%"));
            }
            if (f.entityType() != null && !f.entityType().isBlank()) {
                p.add(cb.equal(root.get("entityType"), f.entityType().trim().toUpperCase()));
            }
            if (f.from() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("occurredAt"), f.from()));
            }
            if (f.to() != null) {
                p.add(cb.lessThan(root.get("occurredAt"), f.to()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        return PageResponse.from(repository.findAll(spec, pageable), a -> new AuditView(a.getId(), a.getActorUserId(),
                a.getActorType(), a.getAction(), a.getEntityType(), a.getEntityId(), a.getDetails(), a.getIpAddress(),
                a.getCorrelationId(), a.getOccurredAt()));
    }
}
