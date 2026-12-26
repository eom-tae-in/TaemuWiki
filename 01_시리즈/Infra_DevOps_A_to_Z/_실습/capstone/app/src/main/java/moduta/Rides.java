package moduta;

import java.util.*;
import org.slf4j.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 대여 한 건을 확보해요. 자전거, 대여, 장치에 보낼 명령을 한 트랜잭션에 적어요. */
@Service
@ConditionalOnExpression("'${app.role}' == 'api' or '${app.role}' == 'worker'")
class Rides {
    record Ride(String id, String region, String bikeId, String userId, String status) { }
    static class Refused extends RuntimeException { final int code; Refused(int code, String why) { super(why); this.code = code; } }

    private static final Logger log = LoggerFactory.getLogger(Rides.class);
    private final JdbcClient db;
    Rides(JdbcClient db) { this.db = db; }

    //#region reserve
    @Transactional
    Ride reserve(String key, String user, String region, String bike) {
        var request = region + "/" + bike;
        var before = byKey(user, key, request);
        if (before.isPresent()) return before.get();       // 이미 처리한 요청이에요

        int held = db.sql("""
                update bikes set status = 'HELD', version = version + 1
                where region = ? and id = ? and status = 'AVAILABLE'""")
                .params(region, bike).update();
        if (held == 0) throw new Refused(409, "BIKE_NOT_AVAILABLE");  // 남이 먼저

        var id = "R-" + UUID.randomUUID().toString().substring(0, 8);
        db.sql("insert into rides (id, region, bike_id, user_id, idem_key, request, status) values (?, ?, ?, ?, ?, ?, 'PENDING')")
                .params(id, region, bike, user, key, request).update();
        db.sql("insert into commands (id, ride_id, kind, status) values (?, ?, 'UNLOCK', 'READY')")
                .params("C" + id.substring(1), id).update();                   // 보낼 일도 같은 트랜잭션에
        log.info("ride={} command=C{} region={} bike={} accepted", id, id.substring(1), region, bike);   // 누구인지는 안 적어요
        return find(id).orElseThrow();
    }
    //#endregion reserve

    /** 같은 키가 동시에 둘 오면 하나는 유일 제약에 걸려요. 그때는 먼저 끝난 결과를 읽어 줘요. */
    Ride reserveOnce(Rides self, String key, String user, String region, String bike) {
        try { return self.reserve(key, user, region, bike); }
        catch (DuplicateKeyException | Refused e) { return byKey(user, key, region + "/" + bike).orElseThrow(() -> e); }
    }

    Optional<Ride> byKey(String user, String key, String request) {
        var row = db.sql("select id, request from rides where user_id = ? and idem_key = ?").params(user, key).query((r, i) -> new String[] {r.getString(1), r.getString(2)}).optional();
        if (row.isPresent() && !row.get()[1].equals(request)) throw new Refused(422, "KEY_REUSED_WITH_OTHER_REQUEST");
        return row.flatMap(x -> find(x[0]));
    }

    Optional<Ride> find(String id) {
        return db.sql("select id, region, bike_id, user_id, status from rides where id = ?").param(id).query(Ride.class).optional();
    }

    Optional<String> bike(String region, String id) {
        return db.sql("select region || ':' || id || ' ' || status || ' v' || version from bikes where region = ? and id = ?").params(region, id).query(String.class).optional();
    }

    Optional<Integer> points(String user) { return db.sql("select balance from wallets where user_id = ?").param(user).query(Integer.class).optional(); }
}
