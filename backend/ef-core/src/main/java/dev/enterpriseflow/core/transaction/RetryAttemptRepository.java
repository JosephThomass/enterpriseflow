package dev.enterpriseflow.core.transaction;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RetryAttemptRepository extends JpaRepository<RetryAttemptEntity, UUID> {

    List<RetryAttemptEntity> findByTransactionIdOrderByExecutedAtAsc(UUID transactionId);

    Page<RetryAttemptEntity> findByTriggerIn(List<String> triggers, Pageable pageable);
}
