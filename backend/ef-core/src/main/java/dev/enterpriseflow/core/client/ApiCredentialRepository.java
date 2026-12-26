package dev.enterpriseflow.core.client;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApiCredentialRepository extends JpaRepository<ApiCredentialEntity, UUID> {

    Optional<ApiCredentialEntity> findByKeyPrefix(String keyPrefix);

    List<ApiCredentialEntity> findByClientIdOrderByCreatedAtDesc(UUID clientId);

    @Modifying
    @Query("update ApiCredentialEntity c set c.status = 'REVOKED', c.revokedAt = :now where c.clientId = :clientId and c.status = 'ACTIVE'")
    int revokeAllForClient(@Param("clientId") UUID clientId, @Param("now") Instant now);

    @Modifying
    @Query("update ApiCredentialEntity c set c.lastUsedAt = :now where c.id = :id")
    int touch(@Param("id") UUID id, @Param("now") Instant now);
}
