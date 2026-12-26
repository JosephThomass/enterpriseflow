package dev.enterpriseflow.core.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InvoiceRepository extends JpaRepository<InvoiceEntity, UUID>, JpaSpecificationExecutor<InvoiceEntity> {

    boolean existsByClientIdAndInvoiceNumber(UUID clientId, String invoiceNumber);

    @Query("select i from InvoiceEntity i left join fetch i.items where i.id = :id")
    Optional<InvoiceEntity> findWithItems(@Param("id") UUID id);

    /** Same supplier, same amount, close dates, different invoice number: a likely duplicate (WF-3). */
    @Query("""
            select count(i) from InvoiceEntity i
            where i.clientId = :clientId and i.id <> :excludeId
              and i.supplierTaxId = :supplierTaxId and i.totalAmount = :total
              and i.invoiceDate between :from and :to
            """)
    long countPossibleDuplicates(@Param("clientId") UUID clientId, @Param("excludeId") UUID excludeId,
                                 @Param("supplierTaxId") String supplierTaxId, @Param("total") BigDecimal total,
                                 @Param("from") LocalDate from, @Param("to") LocalDate to);
}
