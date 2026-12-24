package bike.outbox;

import bike.Bike;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 밖에 알릴 일을 적어 두는 표. */
@Component
public class Outbox {
    public record Row(long id, Bike bike) { }
    private final JdbcClient db;
    public Outbox(JdbcClient db) { this.db = db; }

    // #region add
    /** 업무를 바꾼 트랜잭션 안에서만 부를 수 있어요. 밖에서 부르면 오류예요. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void add(Bike b) {
        db.sql("""
                INSERT INTO outbox (tenant_id, bike_id, version_no, bike_state)
                VALUES (?, ?, ?, ?)
                """).params(b.tenant(), b.id(), b.version(), b.state()).update();
    }
    // #endregion

    // #region take
    /** 아직 안 알린 것을 오래된 순서로 집어요. 다른 서버가 쥔 줄은 건너뛰어요. */
    List<Row> waiting(int most) {
        return db.sql("""
                SELECT id, tenant_id, bike_id, version_no, bike_state FROM outbox
                WHERE published_at IS NULL ORDER BY id LIMIT ?
                FOR UPDATE SKIP LOCKED
                """).param(most).query((r, n) -> new Row(r.getLong(1),
                    new Bike(r.getString(2), r.getString(3), r.getInt(4), r.getString(5)))).list();
    }
    // #endregion
    void published(long id) { db.sql("UPDATE outbox SET published_at = CURRENT_TIMESTAMP(3) WHERE id = ?").param(id).update(); }
    public int left() { return db.sql("SELECT COUNT(*) FROM outbox WHERE published_at IS NULL").query(Integer.class).single(); }
}
