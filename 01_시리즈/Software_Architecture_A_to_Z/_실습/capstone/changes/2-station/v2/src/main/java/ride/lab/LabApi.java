package ride.lab;

import java.time.Instant;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

/** 실습용 문. 시계, 고장, 처음 상태. 진짜 앱에는 없어야 해요. */
@RestController
class LabApi {
    private final JdbcTemplate rental, rewards; private final LabClock clock; private final List<LabReset> more;
    LabApi(@Qualifier("rentalDb") DataSource rental, @Qualifier("rewardDb") DataSource rewards, LabClock clock, List<LabReset> more) { this.rental = new JdbcTemplate(rental); this.rewards = new JdbcTemplate(rewards); this.clock = clock; this.more = more; }

    @PostMapping("/lab/reset") void reset() {
        Faults.down = false; Faults.loseAnswer.set(0); clock.set(LabClock.START);
        for (var t : List.of("ops_action", "outbox", "rental", "bike", "region")) rental.update("DELETE FROM " + t);
        for (var t : List.of("reward_ledger", "reward_unpaid", "inbox")) rewards.update("DELETE FROM " + t);
        for (var t : List.of("A", "B")) {
            rental.update("INSERT INTO region VALUES(?,TRUE,0)", t);
            for (var b : List.of("B17", "B18")) rental.update("INSERT INTO bike VALUES(?,?,'S1','FREE')", t, b);
            for (var u : List.of("U1", "U2")) rewards.update("INSERT INTO reward_ledger(tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points) VALUES(?,?,'OPENING',?,'-',0,'-',1000)", t, "OPEN-" + u, u);
        }
        more.forEach(LabReset::reset);
    }
    @PostMapping("/lab/clock") void clock(@RequestBody Map<String, Instant> b) { clock.set(b.get("now")); }
    @PostMapping("/lab/faults") void faults(@RequestBody Map<String, String> b) {
        if (b.containsKey("rewards")) Faults.down = b.get("rewards").equals("down");
        if (b.containsKey("loseAnswer")) Faults.loseAnswer.set(Integer.parseInt(b.get("loseAnswer")));
    }
    /** 잘못 만든 소식을 보낼 일에 끼워 넣어요. */
    @PostMapping("/lab/outbox") void outbox(@RequestBody Map<String, String> e) {
        rental.update("INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms,state,attempts,next_ms,queued_ms) VALUES(?,?,?,?,?,?,'WAITING',0,0,?)", e.get("tenant"), e.get("event"), e.get("rental"), e.get("rider"), e.get("bike"), Instant.parse(e.get("at")).toEpochMilli(), System.currentTimeMillis());
    }
}
