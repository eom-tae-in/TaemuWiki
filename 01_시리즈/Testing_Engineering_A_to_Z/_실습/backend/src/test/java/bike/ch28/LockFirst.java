package bike.ch28;

import bike.approval.*;
import bike.approval.Refused.Code;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** 먼저 잠그는 방법. 읽는 순간부터 줄을 쥐고 있어서 다른 쪽은 읽지도 못하고 기다려요. */
public class LockFirst {
    public interface Hook { void locked() throws Exception; }
    private Hook hook = () -> {};
    public void whenLocked(Hook hook) { this.hook = hook; }  // 잠근 자리에서 테스트가 끼어들어요
    private final JdbcClient jdbc;
    public LockFirst(JdbcClient jdbc) { this.jdbc = jdbc; }

    // #region lock
    @Transactional(rollbackFor = Exception.class)
    public Approval approve(ApproveCommand c) throws Exception {
        var bike = jdbc.sql("""
                SELECT bike_state, version_no FROM bike
                WHERE tenant_id = ? AND bike_id = ? FOR UPDATE""")   // 읽으면서 잠가요
                .params(c.tenant(), c.bikeNumber()).query().singleRow();
        hook.locked();
        if (bike.get("bike_state").equals("HELD"))
            throw new Refused(Code.BIKE_UNAVAILABLE);
        return hold(c, (int) bike.get("version_no") + 1);
    }
    // #endregion
    private Approval hold(ApproveCommand c, int version) {
        jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = ? WHERE tenant_id = ? AND bike_id = ?").params(version, c.tenant(), c.bikeNumber()).update();
        jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)").params(c.tenant(), "R-" + c.key(), c.rider(), c.key(), c.bikeNumber(), version).update();
        return new Approval("R-" + c.key(), c, version);
    }
}
