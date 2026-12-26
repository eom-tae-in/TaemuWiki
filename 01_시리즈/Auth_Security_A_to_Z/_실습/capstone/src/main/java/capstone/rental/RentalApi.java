package capstone.rental;

import java.sql.Timestamp;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.*;
import org.springframework.jdbc.core.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

/** 대여와 반납. 업무 규칙은 표의 조건으로 한 번에 확인하고, 자물쇠는 확정된 뒤에 불러요. */
@RestController
class RentalApi {
    private final JdbcTemplate db; private final NamedParameterJdbcTemplate named; private final Policy policy; private final TransactionTemplate tx;
    RentalApi(JdbcTemplate db, Policy p, TransactionTemplate tx) { this.db = db; named = new NamedParameterJdbcTemplate(db); policy = p; this.tx = tx; }

    record Bike(String region, String id, String place) { }
    /** 빌린 사람에게 보이는 칸. */
    record Mine(String region, String id, String bike, String state, Integer fee) { }
    /** 지역 관리자와 위임받은 운영자에게 보이는 칸. 누구인지는 가려요. */
    record Staff(String region, String id, String bike, String state, String rider) { }
    record Ask(String bike) { }

    @GetMapping("/map") List<Bike> map() { return db.query("SELECT b.region, b.id, b.place FROM bike b JOIN region r ON r.id = b.region WHERE b.state = 'FREE' AND r.rent_open ORDER BY 1, 2", (r, n) -> new Bike(r.getString(1), r.getString(2), r.getString(3))); }

    // #region read
    private List<Object> visible(Jwt who, String region, String id) {
        String me = who.getSubject();
        var found = named.query("SELECT r.* FROM rental r WHERE r.region = :region "
                        + (id == null ? "" : "AND r.id = :id ") + "AND " + Policy.SEES
                        + "ORDER BY r.started_at", id == null
                        ? Map.of("region", region, "who", me)
                        : Map.of("region", region, "who", me, "id", id),
                (r, n) -> r.getString("owner").equals(me)
                        ? (Object) new Mine(region, r.getString("id"),
                                r.getString("bike"), r.getString("state"),
                                r.getObject("fee", Integer.class))
                        : new Staff(region, r.getString("id"), r.getString("bike"),
                                r.getString("state"), mask(r.getString("owner"))));
        if (found.stream().anyMatch(Staff.class::isInstance))
            policy.audit(me, "RENTAL_READ", region + "/" + (id == null ? "*" : id), "OK");
        return found;
    }
    @GetMapping("/regions/{region}/rentals")
    List<Object> list(@PathVariable String region, @AuthenticationPrincipal Jwt who) {
        return visible(who, region, null);
    }
    @GetMapping("/regions/{region}/rentals/{id}")
    Object one(@PathVariable String region, @PathVariable String id,
               @AuthenticationPrincipal Jwt who) {
        return Policy.one(visible(who, region, id));
    }
    // #endregion
    static String mask(String who) { return who.charAt(0) + "*".repeat(who.length() - 1); }

    // #region rent
    /** 지역 줄을 잠그고 확인해요. 중지와 대여가 겹치면 먼저 잠근 쪽이 먼저예요. */
    @PostMapping("/regions/{region}/rentals")
    ResponseEntity<Mine> rent(@PathVariable String region, @RequestBody Ask ask,
            @RequestHeader("Idempotency-Key") String key,
            @AuthenticationPrincipal Jwt who) {
        String me = who.getSubject();
        try {
            return tx.execute(t -> {
                var open = db.queryForList("SELECT rent_open FROM region "
                        + "WHERE id = ? FOR UPDATE", Boolean.class, region);
                var before = same(me, key);                // 두 번째로 온 같은 요청
                if (before != null) return ResponseEntity.ok(before);
                if (!policy.is("RIDER", me, region)) throw Policy.hidden();
                if (!Policy.one(open)) throw closed("지역이 새 대여를 멈췄어요");
                if (db.update("UPDATE bike SET state = 'RENTED' WHERE region = ? "
                        + "AND id = ? AND state = 'FREE'", region, ask.bike()) == 0)
                    throw closed("자전거가 방금 나갔어요");
                String id = UUID.randomUUID().toString();
                db.update("INSERT INTO rental (region, id, owner, bike, ask_key, "
                        + "state, started_at) VALUES (?, ?, ?, ?, ?, 'ACTIVE', "
                        + "CURRENT_TIMESTAMP)", region, id, me, ask.bike(), key);
                policy.audit(me, "RENT", region + "/" + id, "OK");
                return ResponseEntity.status(201).body(
                        new Mine(region, id, ask.bike(), "ACTIVE", null));
            });
        } catch (DuplicateKeyException e) {
            return ResponseEntity.ok(same(me, key));
        }
    }
    // #endregion
    private Mine same(String me, String key) { return db.query("SELECT region, id, bike, state, fee FROM rental WHERE owner = ? AND ask_key = ?", (r, n) -> new Mine(r.getString(1), r.getString(2), r.getString(3), r.getString(4), r.getObject(5, Integer.class)), me, key).stream().findFirst().orElse(null); }
    private static ResponseStatusException closed(String why) { return new ResponseStatusException(HttpStatus.CONFLICT, why); }

    // #region return
    /** 반납은 지역이 멈췄어도 받아요. 소속이 끝났으면 받아 두고 사람이 봐요. */
    @PostMapping("/regions/{region}/rentals/{id}/return-requests")
    ResponseEntity<Map<String, String>> giveBack(@PathVariable String region,
            @PathVariable String id, @AuthenticationPrincipal Jwt who) {
        String me = who.getSubject();
        String state = tx.execute(t -> {
            String next = policy.is("RIDER", me, region) ? "RETURNING" : "REVIEW";
            int won = db.update("UPDATE rental SET state = ?, "
                    + "asked_at = CURRENT_TIMESTAMP WHERE region = ? AND id = ? "
                    + "AND owner = ? AND state = 'ACTIVE'", next, region, id, me);
            if (won == 1) {
                db.update("INSERT INTO lock_command (key_id, region, rental, bike) "
                        + "SELECT 'close-' || region || '-' || id, region, id, "
                        + "bike FROM rental WHERE region = ? AND id = ?",
                        region, id);
                policy.audit(me, "RETURN_ASK", region + "/" + id, next);
                return next;
            }
            return db.queryForList("SELECT state FROM rental WHERE region = ? "
                    + "AND id = ? AND owner = ?", String.class, region, id, me)
                    .stream().findFirst().orElse(null);   // 이미 받은 요청이면 지금 상태
        });
        if (state == null) {
            policy.audit(me, "RETURN_ASK", region + "/" + id, "NOT_VISIBLE");
            throw Policy.hidden();
        }
        return ResponseEntity.status(state.equals("CLOSED") ? 200 : 202)
                .body(Map.of("state", state));
    }
    // #endregion

    record Pay(String id, int amount, String note) { }
    @GetMapping("/regions/{region}/compensations") List<Pay> pays(@PathVariable String region, @AuthenticationPrincipal Jwt who) {
        boolean manager = policy.is("MANAGER", who.getSubject(), region); if (!manager && !policy.is("RIDER", who.getSubject(), region)) throw Policy.hidden();
        return db.query("SELECT id, amount, public_note, staff_note FROM compensation WHERE region = ? AND (? OR member = ?) ORDER BY id", (r, n) -> new Pay(r.getString(1), r.getInt(2), manager && r.getString(4) != null ? r.getString(3) + " / " + r.getString(4) : r.getString(3)), region, manager, who.getSubject());
    }
    @PutMapping("/regions/{region}/rent-open") void open(@PathVariable String region, @RequestBody Map<String, Boolean> body, @AuthenticationPrincipal Jwt who) {
        if (!policy.is("MANAGER", who.getSubject(), region)) { policy.audit(who.getSubject(), "RENT_OPEN", region, "NOT_VISIBLE"); throw Policy.hidden(); }
        boolean open = Boolean.TRUE.equals(body.get("open"));
        tx.executeWithoutResult(t -> { db.update("UPDATE region SET rent_open = ? WHERE id = ?", open, region); policy.audit(who.getSubject(), "RENT_OPEN", region, open ? "OPEN" : "STOP"); });
    }
}
