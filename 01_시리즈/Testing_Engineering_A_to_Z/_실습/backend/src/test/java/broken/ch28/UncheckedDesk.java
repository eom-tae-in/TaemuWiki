package broken.ch28;

import bike.approval.*;
import bike.approval.Refused.Code;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/** 결함: 읽을 때만 확인하고, 바꿀 때는 본 그대로인지 묻지 않아요. */
public class UncheckedDesk {
    private final BikeRepository bikes;
    private final JdbcClient jdbc;
    public UncheckedDesk(BikeRepository bikes, JdbcClient jdbc) { this.bikes = bikes; this.jdbc = jdbc; }

    // #region wrong
    @Transactional
    public Approval approve(ApproveCommand c) {
        Bike bike = bikes.findById(c.bikeId()).orElseThrow();
        if (bike.state() == Bike.State.HELD) throw new Refused(Code.BIKE_UNAVAILABLE);

        jdbc.sql("""
                UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1
                WHERE tenant_id = ? AND bike_id = ?""")              // 결함: 조건이 없어요
                .params(c.tenant(), c.bikeNumber()).update();
        return save(c);
    }
    // #endregion
    private Approval save(ApproveCommand c) {
        int held = jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?").params(c.tenant(), c.bikeNumber()).query(Integer.class).single();
        var a = new Approval("R" + UUID.randomUUID().toString().substring(0, 8), c, held);
        jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)").params(c.tenant(), a.number(), c.rider(), c.key(), c.bikeNumber(), held).update();
        return a;
    }
}
