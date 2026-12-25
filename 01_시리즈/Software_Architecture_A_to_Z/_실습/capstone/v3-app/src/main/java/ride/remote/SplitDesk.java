package ride.remote;

import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import ride.login.Who;
import ride.ops.OpsLog;
import ride.remote.RewardClient.Line;

/** 지급하는 쪽을 지역마다 옮겨요. 중간에 끊기면 "아무도 지급하지 않음"으로 멈추고, 다시 누르면 이어서 해요. */
@RestController
@RequestMapping("/ops/tenants/{t}")
class SplitDesk {
    record Move(String to, String why) { }
    record Shadow(int checked, int different, List<Differ> examples) { }
    record Differ(String event, String here, String there) { }
    private final SplitStore store; private final RewardClient there; private final OpsLog log;
    SplitDesk(SplitStore store, RewardClient there, OpsLog log) { this.store = store; this.there = there; this.log = log; }

    @PostMapping("/rewards-owner") ResponseEntity<Object> move(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth, @RequestBody Move m) {
        log.write(Who.operator(auth, t), "지급하는 쪽을 " + m.to() + "로", m.why());
        if (m.to().equals("REMOTE") && different(t) > 0) return ResponseEntity.status(409).body(Map.of("code", "SHADOW_DIFFERS", "different", different(t)));
        try { if (m.to().equals("REMOTE")) toRemote(t); else toLocal(t); } catch (RestClientException e) { return ResponseEntity.status(503).body(Map.of("code", "TRY_LATER", "owner", owner(t))); }
        return ResponseEntity.ok(Map.of("owner", owner(t)));
    }
    @GetMapping("/shadow") Object shadow(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth) {
        Who.operator(auth, t);
        return new Shadow(store.db.queryForObject("SELECT COUNT(*) FROM shadow_check WHERE tenant=?", Integer.class, t), different(t), store.db.query("SELECT event_id, here, there FROM shadow_check WHERE tenant=? AND here<>there ORDER BY event_id", (rs, n) -> new Differ(rs.getString(1), rs.getString(2), rs.getString(3)), t));
    }
    /** 틀린 곳을 고쳤으면 견주기를 처음부터 다시 해요. 옛 기록만 지우고 넘어가지 않도록 까닭을 남겨요. */
    @PostMapping("/shadow/again") void again(@PathVariable String t, @RequestHeader(value = "Authorization", required = false) String auth, @RequestBody Move m) {
        log.write(Who.operator(auth, t), "견주기를 처음부터 다시", m.why());
        store.db.update("DELETE FROM shadow_check WHERE tenant=?", t);
    }
    private int different(String t) { return store.db.queryForObject("SELECT COUNT(*) FROM shadow_check WHERE tenant=? AND here<>there", Integer.class, t); }
    private String owner(String t) { return store.in(() -> store.lock(t)).who(); }

    //#region move
    /** 멈추고, 차례 번호를 올려요. 하던 지급이 있으면 끝나기를 기다려요. */
    private int stop(String t) {
        return store.in(() -> {
            int next = store.lock(t).epoch() + 1;
            store.owner(t, "MOVING", next);        // 이제 아무도 안 줘요
            return next;
        });
    }
    private void toRemote(String t) {
        int epoch = stop(t);
        var known = there.turn(t, true, epoch, paidHere(t));  // 준 기록부터
        store.in(() -> {
            store.replaceView(t, known);
            store.owner(t, "REMOTE", epoch);
            return null;
        });
    }
    private void toLocal(String t) {
        int epoch = stop(t);
        var known = there.turn(t, false, epoch, List.of());   // 새 쪽을 멈춰요
        store.in(() -> {
            known.forEach(l -> bring(t, l));                  // 새 쪽이 준 기록
            store.owner(t, "LOCAL", epoch);
            return null;
        });
    }
    //#endregion
    private List<Line> paidHere(String t) { return store.db.query("SELECT rental_id, purpose, rider, bike, at_ms, policy_version AS policy, points FROM reward_ledger WHERE tenant=? ORDER BY at_ms, rental_id", SplitDesk::line, t); }
    private static Line line(java.sql.ResultSet rs, int n) throws java.sql.SQLException {
        String rental = rs.getString("rental_id"), rider = rs.getString("rider");
        return new Line(rental, rs.getString("purpose"), rider, rental + "|" + rider + "|" + rs.getString("bike") + "|" + rs.getLong("at_ms"), rs.getString("policy"), rs.getInt("points"), 0);
    }
    private void bring(String t, Line l) {
        var f = l.fact().split("\\|");
        store.db.update("INSERT INTO reward_ledger(tenant,rental_id,purpose,rider,bike,at_ms,policy_version,points) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT DO NOTHING", t, l.rental(), l.purpose(), l.rider(), f[2], Long.parseLong(f[3]), l.policy(), l.points());
    }
}
