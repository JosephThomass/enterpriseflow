package dev.enterpriseflow.core.client;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ApiUsageLogRepository extends JpaRepository<ApiUsageLogEntity, UUID> {
}
