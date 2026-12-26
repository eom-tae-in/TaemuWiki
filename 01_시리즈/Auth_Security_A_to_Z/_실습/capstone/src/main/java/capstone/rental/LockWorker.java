package capstone.rental;

import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/** 확정된 반납 요청을 자물쇠에 보내요. 답이 없으면 "모름"으로 두고 같은 번호로 다시 물어요. */
@Component
class LockWorker {
    private final JdbcTemplate db; private final TransactionTemplate tx; private final String lock;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build();
    LockWorker(JdbcTemplate db, TransactionTemplate tx, @Value("${ride.outside-url}") String outside) { this.db = db; this.tx = tx; lock = outside; }

    // #region work
    @Scheduled(fixedDelay = 100)
    void work() {
        for (var c : db.queryForList("SELECT * FROM lock_command "
                + "WHERE state <> 'DONE'")) {
            String key = c.get("KEY_ID").toString();
            boolean first = c.get("STATE").equals("READY");
            db.update("UPDATE lock_command SET tries = tries + 1 "
                    + "WHERE key_id = ?", key);
            // 처음은 닫으라고, 답을 놓친 뒤에는 어떻게 됐는지만 물어요
            var got = first
                    ? call("POST", "/lock/" + c.get("BIKE") + "/close?key=" + key)
                    : call("GET", "/lock/commands/" + key);
            if (got.contains("LOCKED")) settle(c, "CLOSED");
            else if (got.contains("JAMMED")) settle(c, "REVIEW");
            else if (got.equals("404")) state(key, "READY");       // 받은 적이 없대요
            else {
                state(key, "UNKNOWN");
                db.update("UPDATE rental SET state = 'UNKNOWN' WHERE region = ? "
                        + "AND id = ? AND state = 'RETURNING'",
                        c.get("REGION"), c.get("RENTAL"));
            }
        }
    }
    // #endregion
    // #region settle
    /** 요금은 청한 시각까지. 사람이 볼 대여는 돈을 확정하지 않아요. */
    private void settle(Map<String, Object> c, String result) {
        tx.executeWithoutResult(t -> {
            state(c.get("KEY_ID").toString(), "DONE");
            // MINUTE로 세면 12:00:59에서 12:01:01까지가 1분이 돼요. 초로 세고 나눠요.
            int closed = result.equals("CLOSED") ? db.update("UPDATE rental "
                    + "SET state = 'CLOSED', fee = 1000 + 100 * "
                    + "(DATEDIFF(SECOND, started_at, asked_at) / 60) "
                    + "WHERE region = ? AND id = ? "
                    + "AND state IN ('RETURNING', 'UNKNOWN')",
                    c.get("REGION"), c.get("RENTAL")) : 0;
            if (closed == 0) {
                db.update("UPDATE rental SET state = 'REVIEW' WHERE region = ? "
                        + "AND id = ?", c.get("REGION"), c.get("RENTAL"));
                return;
            }
            db.update("INSERT INTO ledger (region, rental, amount, why) SELECT "
                    + "region, id, fee, '요금' FROM rental "
                    + "WHERE region = ? AND id = ?",
                    c.get("REGION"), c.get("RENTAL"));
            db.update("UPDATE bike SET state = 'FREE' WHERE region = ? AND id = ?",
                    c.get("REGION"), c.get("BIKE"));
            db.update("INSERT INTO push_job (member, text) SELECT owner, "
                    + "'반납을 확인했어요' FROM rental WHERE region = ? AND id = ?",
                    c.get("REGION"), c.get("RENTAL"));
        });
    }
    // #endregion
    private void state(String key, String s) { db.update("UPDATE lock_command SET state = ? WHERE key_id = ?", s, key); }

    /** 푸시는 보내는 순간에 살아 있는 기기에만 가요. */
    @Scheduled(fixedDelay = 100) void push() {
        for (var j : db.queryForList("SELECT no, member, text FROM push_job WHERE NOT done")) {
            for (String token : db.queryForList("SELECT token FROM push_device WHERE member = ?", String.class, j.get("MEMBER"))) call("POST", "/push/" + token, j.get("TEXT").toString());
            db.update("UPDATE push_job SET done = TRUE WHERE no = ?", j.get("NO"));
        }
    }
    private String call(String method, String path, String... body) {
        try {
            var r = http.send(HttpRequest.newBuilder(URI.create(lock + path)).timeout(Duration.ofMillis(500)).header("Content-Type", "text/plain;charset=UTF-8").method(method, body.length == 0 ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body[0])).build(), HttpResponse.BodyHandlers.ofString());
            return r.statusCode() == 200 ? r.body() : "" + r.statusCode();
        } catch (Exception e) { return "모름"; }
    }
}
