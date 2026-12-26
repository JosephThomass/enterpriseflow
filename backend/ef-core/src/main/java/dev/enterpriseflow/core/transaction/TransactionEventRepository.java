package dev.enterpriseflow.core.transaction;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TransactionEventRepository extends JpaRepository<TransactionEventEntity, UUID> {

    List<TransactionEventEntity> findByTransactionIdOrderByOccurredAtAsc(UUID transactionId);
}
