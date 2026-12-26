package dev.enterpriseflow.core.transaction;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<TransactionEntity, UUID>,
        JpaSpecificationExecutor<TransactionEntity> {

    /**
     * Atomically claims a transaction for processing. Returns 0 if another worker or a duplicate
     * delivery already took it. A PROCESSING row older than {@code staleBefore} (crashed worker) can
     * be reclaimed. This single guarded UPDATE is what makes redelivered messages harmless (RETRY-6).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update TransactionEntity t
               set t.status = dev.enterpriseflow.core.transaction.TransactionStatus.PROCESSING,
                   t.processingStartedAt = :now,
                   t.version = t.version + 1
             where t.id = :id
               and (t.status in (dev.enterpriseflow.core.transaction.TransactionStatus.PENDING,
                                 dev.enterpriseflow.core.transaction.TransactionStatus.RETRY_SCHEDULED)
                    or (t.status = dev.enterpriseflow.core.transaction.TransactionStatus.PROCESSING
                        and t.processingStartedAt < :staleBefore))
            """)
    int claim(@Param("id") UUID id, @Param("now") Instant now, @Param("staleBefore") Instant staleBefore);

    long countByStatus(TransactionStatus status);
}
