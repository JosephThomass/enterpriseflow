package dev.enterpriseflow.core.workflow;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkflowVersionRepository extends JpaRepository<WorkflowVersionEntity, UUID> {

    Optional<WorkflowVersionEntity> findByWorkflowIdAndVersionNumber(UUID workflowId, int versionNumber);

    List<WorkflowVersionEntity> findByWorkflowIdOrderByVersionNumberDesc(UUID workflowId);
}
