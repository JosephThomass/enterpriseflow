package dev.enterpriseflow.core.validation;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ValidationRuleRepository extends JpaRepository<ValidationRuleEntity, UUID> {

    List<ValidationRuleEntity> findAllByOrderByCodeAsc();

    List<ValidationRuleEntity> findByEnabledTrueOrderByCodeAsc();
}
