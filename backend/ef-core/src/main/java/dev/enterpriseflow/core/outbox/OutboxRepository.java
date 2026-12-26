package dev.enterpriseflow.core.outbox;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxRepository extends JpaRepository<OutboxEventEntity, UUID> {

    /** SKIP LOCKED lets several relay instances run without publishing the same row twice. */
    @Query(value = """
            select * from outbox_events
            where published_at is null and publish_attempts < :maxAttempts
            order by created_at
            limit :batch
            for update skip locked
            """, nativeQuery = true)
    List<OutboxEventEntity> lockNextBatch(@Param("batch") int batch, @Param("maxAttempts") int maxAttempts);

    @Query("select count(o) from OutboxEventEntity o where o.publishedAt is null")
    long countPending();

    @Query("select min(o.createdAt) from OutboxEventEntity o where o.publishedAt is null")
    Instant oldestPending();
}
