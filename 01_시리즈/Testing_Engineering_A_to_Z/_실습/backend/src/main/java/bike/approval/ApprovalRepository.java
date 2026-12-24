package bike.approval;

import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ApprovalRepository extends JpaRepository<Approval, ApprovalId> {
    @Query("""
            select a from Approval a
            where a.id.tenant = :#{#c.tenant()} and a.rider = :#{#c.rider()}
              and a.operation = 'APPROVE' and a.key = :#{#c.key()}""")
    Optional<Approval> findSame(@Param("c") ApproveCommand c);
}
