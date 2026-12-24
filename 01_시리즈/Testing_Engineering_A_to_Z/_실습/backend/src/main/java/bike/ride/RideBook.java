package bike.ride;

import bike.approval.*;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.*;

import java.util.Optional;

/** 명령과 대여를 적는 장부. */
@Repository @Profile("ride")
public class RideBook {
    protected final JdbcClient jdbc;
    private final ApprovalRepository approvals;
    private final Ids ids;
    public RideBook(JdbcClient jdbc, ApprovalRepository approvals, Ids ids) { this.jdbc = jdbc; this.approvals = approvals; this.ids = ids; }

    /** 보내기 전에 먼저 적어요. 보내다 죽어도 무엇을 물어봐야 하는지 남아요. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String commandFor(String tenant, String approval) {
        String command = ids.next("D");
        jdbc.sql("INSERT INTO unlock_command VALUES (?, ?, ?, 'PENDING')").params(tenant, command, approval).update();
        return command;
    }

    /** 열린 것을 확인했을 때만 대여가 시작돼요. 두 번 확인해도 대여는 하나예요. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void started(String tenant, String command, long openedAt) {
        int first = jdbc.sql("UPDATE unlock_command SET told = 'OPENED' WHERE tenant_id = ? AND command_id = ? AND told = 'PENDING'").params(tenant, command).update();
        if (first == 0) return;
        String approval = jdbc.sql("SELECT approval_id FROM unlock_command WHERE tenant_id = ? AND command_id = ?").params(tenant, command).query(String.class).single();
        Approval a = approvals.findById(new ApprovalId(tenant, approval)).orElseThrow();
        jdbc.sql("INSERT INTO ride VALUES (?, ?, ?, ?, ?, ?, ?, NULL)").params(tenant, ids.next("R"), approval, a.rider(), a.bikeNumber(), a.heldVersion(), openedAt).update();
    }

    public Optional<Ride> find(String tenant, String ride) { return jdbc.sql("SELECT * FROM ride WHERE tenant_id = ? AND ride_id = ?").params(tenant, ride).query(Ride.class).optional(); }

    // #region lock
    /** 같은 대여를 바꾸는 일은 한 번에 하나씩이에요. */
    public Optional<Ride> lock(String tenant, String ride) {
        return jdbc.sql("""
                SELECT * FROM ride
                WHERE tenant_id = ? AND ride_id = ? FOR UPDATE""")
                .params(tenant, ride).query(Ride.class).optional();
    }
    // #endregion
    public void returned(Ride ride, long at) { jdbc.sql("UPDATE ride SET returned_at = ? WHERE tenant_id = ? AND ride_id = ?").params(at, ride.tenantId(), ride.rideId()).update(); }
}
