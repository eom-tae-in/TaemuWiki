package moduta;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface Approvals extends JpaRepository<Approval, Approval.Id> {
    Optional<Approval> findByTenantIdAndRiderIdAndOperationNameAndKey(String tenantId, String riderId, String operationName, String key);
}
