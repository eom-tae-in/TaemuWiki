package moduta;

import java.util.concurrent.locks.ReentrantLock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 서버 안 자물쇠로 지켜요. 커밋한 뒤에 풀어서, 서버가 한 대라면 틀리지 않아요. */
// #region local
@Component
@ConditionalOnProperty(name = "moduta.approver", havingValue = "local-lock")
class LocalLockApprover implements Approver {
    private final ReentrantLock lock = new ReentrantLock();   // 이 서버의 메모리
    private final JdbcClient jdbc; private final TransactionTemplate tx;
    LocalLockApprover(JdbcClient j, TransactionTemplate t) { jdbc = j; tx = t; }

    @Override public Approved attempt(Approve c, int seen) {
        lock.lock();
        try {
            return tx.execute(s -> {                          // 커밋까지 잠금 안
                if (!availableAt(c, seen)) throw new Lost();  // 확인하고
                return write(c);                              // 조건 없이 써요
            });
        } finally { lock.unlock(); }
    }
    // #endregion
    boolean availableAt(Approve c, int seen) {
        return jdbc.sql("SELECT COUNT(*) FROM bike WHERE tenant_id = ? AND bike_id = ? AND bike_state = 'AVAILABLE' AND version_no = ?")
                .params(c.tenantId(), c.bikeId(), seen).query(Integer.class).single() == 1;
    }
    Approved write(Approve c) {
        jdbc.sql("UPDATE bike SET bike_state = 'HELD', version_no = version_no + 1 WHERE tenant_id = ? AND bike_id = ?").params(c.tenantId(), c.bikeId()).update();
        int version = jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = ? AND bike_id = ?").params(c.tenantId(), c.bikeId()).query(Integer.class).single();
        var done = new Approved(Ids.approval(), c.bikeId(), version, "HELD");
        jdbc.sql("INSERT INTO approval VALUES (?, ?, ?, 'APPROVE', ?, ?, ?)").params(c.tenantId(), done.approvalId(), c.riderId(), c.key(), c.bikeId(), version).update();
        return done;
    }
}
