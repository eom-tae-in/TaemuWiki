package moduta;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

/** 지금까지 확정된 사실을 새 트랜잭션에서 읽어요. 진 이유도 여기서 찾아요. */
// #region facts
@Component
public class Facts {
    private final JdbcClient jdbc;
    Facts(JdbcClient jdbc) { this.jdbc = jdbc; }

    /** 같은 명령이 이미 성공했으면 그 결과. 같은 키에 다른 자전거면 거절. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<Approved> before(Approve c) {
        var found = succeeded(c.tenantId(), c.riderId(), c.key());
        if (found.isPresent() && !found.get().bikeId().equals(c.bikeId()))
            throw new Refused(Refused.Reason.KEY_REUSED);
        return found;
    }

    /** 이 회원이 이 키로 성공한 승인. 회원과 지역을 빼고 찾으면 안 돼요. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public Optional<Approved> succeeded(String tenant, String rider, String key) {
        return jdbc.sql("""
                SELECT approval_id, bike_id, held_version FROM approval
                WHERE tenant_id = ? AND rider_id = ?
                  AND operation_name = 'APPROVE' AND idem_key = ?
                """).params(tenant, rider, key)
                .query((r, i) -> new Approved(r.getString(1), r.getString(2),
                        r.getInt(3), "HELD")).optional();
    }

    /** 지금 빌릴 수 있는 자전거의 번호. 빌릴 수 없으면 거절. */
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public int availableVersion(Approve c) {
        record Row(String state, int version) { }
        var bike = jdbc.sql("""
                SELECT bike_state, version_no FROM bike
                WHERE tenant_id = ? AND bike_id = ?
                """).params(c.tenantId(), c.bikeId())
                .query((r, i) -> new Row(r.getString(1), r.getInt(2))).optional()
                .orElseThrow(() -> new Refused(Refused.Reason.NO_SUCH_BIKE));
        if (!bike.state().equals("AVAILABLE"))
            throw new Refused(Refused.Reason.BIKE_UNAVAILABLE);
        return bike.version();
    }
}
// #endregion
