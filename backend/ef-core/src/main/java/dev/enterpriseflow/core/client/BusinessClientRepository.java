package dev.enterpriseflow.core.client;

import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BusinessClientRepository extends JpaRepository<BusinessClientEntity, UUID> {

    boolean existsByCodeIgnoreCase(String code);

    @Query("""
            select c from BusinessClientEntity c
            where c.status <> dev.enterpriseflow.core.client.ClientStatus.DELETED
              and (:status is null or c.status = :status)
              and (lower(c.name) like lower(concat('%', :q, '%')) or lower(c.code) like lower(concat('%', :q, '%')))
            """)
    Page<BusinessClientEntity> search(@Param("q") String q, @Param("status") ClientStatus status, Pageable pageable);
}
