package modutta.rental;

import java.time.*;
import java.util.*;
import modutta.shared.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RentalService {
    private final JdbcClient db;
    RentalService(JdbcClient db) { this.db = db; }

    public record Decision(Long rideId, boolean replayed) {}
    public record Ride(long id, String bikeId, RideState state, OffsetDateTime changedAt) {}

    // #region hold
    @Transactional
    public Decision hold(Caller who, String key, String bikeId) {
        int first = db.sql("""
            INSERT INTO ride_intents(tenant_id, user_id, operation, idem_key, fingerprint)
            VALUES (?, ?, 'HOLD', ?, ?) ON CONFLICT DO NOTHING""")
            .params(who.tenant(), who.user(), key, bikeId).update();
        if (first == 0) return replay(who, key, bikeId);        // 전에 본 키예요

        long ride = nextRideNumber();
        var version = db.sql("""
            UPDATE bikes SET held_by = ?, version = version + 1
             WHERE tenant_id = ? AND bike_id = ? AND held_by IS NULL AND in_service
            RETURNING version""")
            .params(ride, who.tenant(), bikeId).query(Long.class).optional();
        if (version.isEmpty()) {                                // 남이 먼저 확보했거나 없는 번호
            mustExist(who, bikeId);
            return settle(who, key, "ALREADY_HELD", null);
        }
        db.sql("""
            INSERT INTO rides(id, tenant_id, bike_id, user_id, state, held_version)
            VALUES (?, ?, ?, ?, 'HELD', ?)""")
            .params(ride, who.tenant(), bikeId, who.user(), version.get()).update();
        db.sql("INSERT INTO lock_commands(ride_id, kind, generation) VALUES (?, 'UNLOCK', ?)")
            .params(ride, version.get()).update();              // 보내지는 않고 적기만 해요
        return settle(who, key, "HELD", ride);
    }
    // #endregion

    // #region replay
    private Decision replay(Caller who, String key, String bikeId) {
        record Old(String fingerprint, String outcome, Long rideId) {}
        var old = db.sql("""
            SELECT fingerprint, outcome, ride_id FROM ride_intents
             WHERE tenant_id = ? AND user_id = ? AND operation = 'HOLD' AND idem_key = ?""")
            .params(who.tenant(), who.user(), key).query(Old.class).single();
        if (!old.fingerprint().equals(bikeId)) throw new Problem(HttpStatus.UNPROCESSABLE_CONTENT,
            "key-reused", "이 요청 키는 다른 자전거에 썼어요", "USE_NEW_KEY");
        return new Decision(old.rideId(), true);                // 처음 정한 답 그대로
    }
    // #endregion
    private long nextRideNumber() {
        return db.sql("SELECT nextval(pg_get_serial_sequence('rides', 'id'))").query(Long.class).single();
    }
    private Decision settle(Caller who, String key, String outcome, Long ride) {
        db.sql("UPDATE ride_intents SET outcome = ?, ride_id = ? WHERE tenant_id = ? AND user_id = ? AND operation = 'HOLD' AND idem_key = ?")
            .params(outcome, ride, who.tenant(), who.user(), key).update();
        return new Decision(ride, false);
    }
    private void mustExist(Caller who, String bikeId) {               // 없는 자전거라면 키도 저장하지 않아요
        if (db.sql("SELECT 1 FROM bikes WHERE tenant_id = ? AND bike_id = ?").params(who.tenant(), bikeId).query(Integer.class).optional().isEmpty())
            throw new Problem(HttpStatus.NOT_FOUND, "bike-not-found", "이 지역에 없는 자전거예요", "CHECK_BIKE_NUMBER");
    }

    public Optional<Ride> find(Caller who, String id) {
        if (!id.matches("R\\d{1,18}")) return Optional.empty();
        return db.sql("SELECT id, bike_id, state, changed_at FROM rides WHERE id = ? AND tenant_id = ? AND (user_id = ? OR ?)")
            .params(Long.parseLong(id.substring(1)), who.tenant(), who.user(), who.role() == Caller.Role.OPERATOR).query(Ride.class).optional();
    }

    // #region move
    /** 상태를 바꾸는 유일한 문. 허용된 곳에서 온 것이 아니면 0줄이 바뀌고 false를 돌려줘요. */
    @Transactional
    public boolean move(long ride, RideState to) {
        return db.sql("""
            UPDATE rides SET state = :to, changed_at = now()
             WHERE id = :id AND state IN (:from)""")
            .param("to", to.name()).param("id", ride)
            .param("from", to.from()).update() == 1;            // from(): 여기로 올 수 있는 상태들
    }
    // #endregion

    @Transactional
    public void askReturn(Caller who, String id) {
        var ride = find(who, id).orElseThrow(() -> new Problem(HttpStatus.NOT_FOUND, "ride-not-found", "그런 대여가 없어요", "CHECK_MY_RIDES"));
        if (move(ride.id(), RideState.RETURN_PENDING)) return;
        var now = find(who, id).orElseThrow().state();          // 못 바꿨다면 지금 상태를 새로 읽어요
        if (now == RideState.RETURN_PENDING || now == RideState.RETURNED) return;     // 또 눌러도 같아요
        throw new Problem(HttpStatus.CONFLICT, "not-returnable", "지금은 반납할 수 없는 상태예요", "CHECK_STATUS");
    }

    // #region returned
    /** 장치가 "잠겼다"고 확인했을 때. 대여, 자전거, 알릴 사건이 함께 바뀌거나 하나도 안 바뀌어요. */
    @Transactional
    public boolean confirmReturn(long ride) {
        if (!move(ride, RideState.RETURNED)) return false;      // 이미 반납됐거나 아직 때가 아니에요
        db.sql("UPDATE rides SET returned_at = now() WHERE id = ?").param(ride).update();
        db.sql("UPDATE bikes SET held_by = NULL, version = version + 1 WHERE held_by = ?")
            .param(ride).update();
        db.sql("""
            INSERT INTO outbox(tenant_id, type, ride_id, payload)
            SELECT tenant_id, 'ride.returned', id, jsonb_build_object(
                     'schema', 1, 'ride_id', 'R' || id, 'user_id', user_id, 'bike_id', bike_id,
                     'held_version', held_version, 'returned_at', returned_at)
              FROM rides WHERE id = ?""").param(ride).update();
        return true;
    }
    // #endregion
}
