package moduta;

import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 반납 사건을 받아 적고, 대여를 끝내고, 포인트를 한 번만 줘요. */
@Service
@ConditionalOnExpression("'${app.role}' == 'api' or '${app.role}' == 'worker'")
class Rewards {
    private static final Logger log = LoggerFactory.getLogger(Rewards.class);
    static final int RETURN_POINTS = 200;
    private final JdbcClient db;
    Rewards(JdbcClient db) { this.db = db; }

    /** 받은 것을 먼저 적어요. 같은 번호가 다시 오면 내용까지 견줘요. */
    @Transactional
    String receive(String eventId, String region, String rideId, String spot) {
        var body = region + "/" + rideId + "/" + spot;
        int added = db.sql("insert into return_events (id, region, ride_id, fingerprint, status) values (?, ?, ?, ?, 'READY') on conflict (id) do nothing")
                .params(eventId, region, rideId, body).update();
        if (added == 1) return "ACCEPTED";
        var first = db.sql("select fingerprint from return_events where id = ?").param(eventId).query(String.class).single();
        if (first.equals(body)) return "ALREADY_HAVE";
        db.sql("insert into suspicious_events (event_id, reason, body) values (?, 'SAME_ID_DIFFERENT_BODY', ?)").params(eventId, body).update();
        return "DIFFERENT_BODY";
    }

    //#region pay
    /** 사건 하나를 끝까지 처리해요. 중간에 멈추면 모두 없던 일이 되고, 다음에 처음부터 해요. */
    @Transactional
    boolean payNext() {
        var e = db.sql("select id, region, ride_id from return_events where status = 'READY' order by received_at limit 1 for update skip locked")
                .query((r, i) -> new String[] {r.getString(1), r.getString(2), r.getString(3)}).optional().orElse(null);
        if (e == null) return false;
        var user = db.sql("update rides set status = 'RETURNED' where id = ? and region = ? and status in ('RIDING','CHECKING','RETURNED') returning user_id")
                .params(e[2], e[1]).query(String.class).optional();
        if (user.isEmpty()) return finish(e[0], "HELD");                       // 모르는 대여, 다른 지역이면 사람이 봐요

        int paid = db.sql("insert into ledger (region, ride_id, rule, user_id, points, event_id) values (?, ?, 'RETURN', ?, ?, ?) on conflict (region, ride_id, rule) do nothing")
                .params(e[1], e[2], user.get(), RETURN_POINTS, e[0]).update();
        if (paid == 1) {                                                       // 원장에 처음 적힌 때만 잔액을 올려요
            db.sql("update wallets set balance = balance + ? where user_id = ?").params(RETURN_POINTS, user.get()).update();
            db.sql("update bikes b set status = 'AVAILABLE', version = version + 1 from rides r where r.id = ? and b.region = r.region and b.id = r.bike_id").param(e[2]).update();
        }
        log.info("ride={} event={} region={} paid={}", e[2], e[0], e[1], paid == 1 ? RETURN_POINTS : 0);
        return finish(e[0], "DONE");
    }
    //#endregion pay
    private boolean finish(String id, String status) { db.sql("update return_events set status = ? where id = ?").params(status, id).update(); return true; }
}
