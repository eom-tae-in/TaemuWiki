package bike.list;

import bike.approval.ApprovalId;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ApprovalRows extends JpaRepository<ApprovalRow, ApprovalId> {
    // #region two
    @Query("""
            select a from ApprovalRow a
            where a.id.tenant = :tenant order by a.id.number""")
    List<ApprovalRow> plain(@Param("tenant") String tenant);

    @Query("""
            select a from ApprovalRow a join fetch a.bike
            where a.id.tenant = :tenant order by a.id.number""")
    List<ApprovalRow> withBike(@Param("tenant") String tenant);
    // #endregion
}
