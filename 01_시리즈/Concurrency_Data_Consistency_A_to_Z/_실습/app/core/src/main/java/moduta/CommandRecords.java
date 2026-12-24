package moduta;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

/** 명령 기록. 상태를 바꾸는 문장마다 "아직 내 시도가 맡고 있나"를 조건으로 붙여요. */
@Component
public class CommandRecords {
    public enum State { PROCESSING, SUCCEEDED, REFUSED, RETRYABLE }
    public record Row(String bikeId, State state, int attemptNo, Integer seen, String approvalId, Integer heldVersion, String refusal) {
        Approved approved() { return new Approved(approvalId, bikeId, heldVersion, "HELD"); }
    }
    private static final String MINE = " WHERE tenant_id = :t AND rider_id = :r AND operation_name = 'APPROVE' AND idem_key = :k";
    private final JdbcClient jdbc; private final int leaseSeconds;
    CommandRecords(JdbcClient jdbc, @Value("${moduta.lease-seconds:10}") int leaseSeconds) { this.jdbc = jdbc; this.leaseSeconds = leaseSeconds; }
    private JdbcClient.StatementSpec sql(String text, Approve c) {
        return jdbc.sql(text).param("t", c.tenantId()).param("r", c.riderId()).param("k", c.key());
    }

    // #region reserve
    /** 처음 온 명령이면 "처리 중"으로 적어요. 이미 있으면 기본키가 막아요. */
    @Transactional
    public void reserve(Approve c) {
        sql("""
            INSERT INTO command_record (tenant_id, rider_id, operation_name,
                idem_key, bike_id, command_state, attempt_no, started_at)
            VALUES (:t, :r, 'APPROVE', :k, :b, 'PROCESSING', 1,
                CURRENT_TIMESTAMP(6))
            """, c).param("b", c.bikeId()).update();
    }
    // #endregion

    @Transactional(readOnly = true)
    public Optional<Row> find(Approve c) {
        return sql("SELECT bike_id, command_state, attempt_no, seen_version, approval_id, held_version, refusal FROM command_record" + MINE, c)
                .query((r, i) -> new Row(r.getString(1), State.valueOf(r.getString(2)), r.getInt(3),
                        r.getObject(4, Integer.class), r.getString(5), r.getObject(6, Integer.class), r.getString(7))).optional();
    }

    // #region takeover
    /** 넘겨받기: 다시 해도 되는 실패거나, 처리 중인 채 한도를 넘겼을 때만. */
    @Transactional
    public boolean takeOver(Approve c, int previous) {
        return sql("""
            UPDATE command_record
            SET command_state = 'PROCESSING', attempt_no = attempt_no + 1,
                started_at = CURRENT_TIMESTAMP(6)
            """ + MINE + """
             AND attempt_no = :previous
             AND (command_state = 'RETRYABLE'
                  OR command_state = 'PROCESSING' AND started_at
                     < CURRENT_TIMESTAMP(6) - INTERVAL '%d' SECOND)
            """.formatted(leaseSeconds), c)
                .param("previous", previous).update() == 1;
    }
    // #endregion

    /** 처음 본 자전거 번호를 고정해요. 다음 시도도 이 번호로 판단해요. */
    @Transactional
    public void pin(Approve c, int mine, int seen) {
        sql("UPDATE command_record SET seen_version = :v" + MINE + " AND attempt_no = :mine AND seen_version IS NULL", c)
                .param("v", seen).param("mine", mine).update();
    }

    // #region succeed
    /** 승인과 같은 트랜잭션에서 불러요. false면 이미 다른 시도가 넘겨받았어요. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean succeed(Approve c, int mine, Approved done) {
        return sql("""
            UPDATE command_record SET command_state = 'SUCCEEDED',
                approval_id = :id, held_version = :held
            """ + MINE + """
             AND attempt_no = :mine AND command_state = 'PROCESSING'
            """, c).param("id", done.approvalId())
                .param("held", done.heldVersion()).param("mine", mine)
                .update() == 1;
    }
    // #endregion

    /** 승인하지 못하고 끝났을 때: 확정된 거절이면 REFUSED, 다시 해도 되면 RETRYABLE. */
    @Transactional
    public boolean end(Approve c, int mine, State state, String refusal) {
        return sql("UPDATE command_record SET command_state = :s, refusal = :why" + MINE + " AND attempt_no = :mine AND command_state = 'PROCESSING'", c)
                .param("s", state.name()).param("why", refusal).param("mine", mine).update() == 1;
    }
}
