package bike.approval;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
public class AttemptLog {
    private final JdbcClient jdbc;
    AttemptLog(JdbcClient jdbc) { this.jdbc = jdbc; }

    // #region write
    /** 승인이 되돌려져도 시도한 사실은 남겨야 해서 따로 커밋해요. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void write(ApproveCommand c, String result) {
        jdbc.sql("INSERT INTO attempt_log (tenant_id, rider_id, idem_key, result_code) VALUES (?, ?, ?, ?)")
                .params(c.tenant(), c.rider(), c.key(), result).update();
    }
    // #endregion
}
