package dev.enterpriseflow.core.transaction;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ValidationResultRepository extends JpaRepository<ValidationResultEntity, UUID> {

    List<ValidationResultEntity> findByTransactionIdOrderBySourceAscCodeAsc(UUID transactionId);

    @Modifying
    @Query("delete from ValidationResultEntity v where v.transactionId = :txId")
    int deleteByTransaction(@Param("txId") UUID txId);
}
