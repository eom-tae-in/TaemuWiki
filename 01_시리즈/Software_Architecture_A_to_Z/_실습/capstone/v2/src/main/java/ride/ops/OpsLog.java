package ride.ops;

import java.time.InstantSource;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ride.login.Who;

/** 손으로 한 일의 기록. 일을 하기 전에 까닭부터 적어요. 그래서 "하려던 일"이 남고, 됐는지는 결과를 봐야 해요. */
@Component
public class OpsLog {
    private final JdbcTemplate db; private final InstantSource clock;
    OpsLog(@Qualifier("rentalDb") DataSource ds, InstantSource clock) { this.db = new JdbcTemplate(ds); this.clock = clock; }

    public void write(Who who, String what, String why) {
        if (why == null || why.isBlank()) throw new IllegalArgumentException("까닭을 적어 주세요");
        db.update("INSERT INTO ops_action(tenant,who,what,why,at_ms) VALUES(?,?,?,?,?)", who.tenant(), who.name(), what, why, clock.instant().toEpochMilli());
    }
    record Action(String who, String what, String why) { }
    List<Action> of(String tenant) { return db.query("SELECT who, what, why FROM ops_action WHERE tenant=? ORDER BY no", (rs, n) -> new Action(rs.getString(1), rs.getString(2), rs.getString(3)), tenant); }
}
