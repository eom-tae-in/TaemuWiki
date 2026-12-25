package first;

import first.Refused.Retry;
import java.time.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 대여, 반납, 지급을 한곳에서 해요. 메서드 하나가 트랜잭션 하나예요. */
@Service
public class RideService {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), MAY = Instant.parse("2026-04-30T15:00:00Z");
    static final Set<String> DESIGNATED = Set.of("A/S1", "B/S1");
    public record Rental(String rental, String rider, String bike, String key, String command, String state, Instant startedAt, Instant returnedAt, String station, String unpaid) { }
    public record Reward(String status, Integer points, String policy) { }
    record Action(String who, String what, String why) { }
    record Item(String rental, String purpose, int points, String policy) { }

    private final JdbcTemplate db; private final LabClock clock;
    private volatile boolean rewardsDown;
    RideService(JdbcTemplate db, LabClock clock) { this.db = db; this.clock = clock; }

    private static final RowMapper<Rental> RENTAL = (rs, n) -> { Long end = rs.getObject("returned_ms", Long.class); return new Rental(rs.getString("rental"), rs.getString("rider"), rs.getString("bike"), rs.getString("request_key"), rs.getString("command"), rs.getString("state"), Instant.ofEpochMilli(rs.getLong("started_ms")), end == null ? null : Instant.ofEpochMilli(end), rs.getString("returned_station"), rs.getString("unpaid")); };

    //#region rent
    @Transactional
    public Rental rent(String tenant, String rider, String key, String bike) {
        // 지역의 줄을 잠가요. 정지와 대여가 한 줄로 서요
        var region = db.queryForMap("SELECT * FROM region WHERE tenant=? FOR UPDATE", tenant);
        var again = db.query("SELECT * FROM rental WHERE tenant=? AND rider=? AND request_key=?", RENTAL, tenant, rider, key);
        if (!again.isEmpty()) {
            if (!again.get(0).bike().equals(bike)) throw new Refused(409, "KEY_REUSED", Retry.DO_NOT_RETRY, "같은 요청 번호로 다른 자전거를 골랐어요");
            return again.get(0);
        }
        if (!region.get("state").equals("OPEN")) throw new Refused(409, "REGION_STOPPED", Retry.DO_NOT_RETRY, "지금은 새로 빌릴 수 없어요");
        int got = db.update("UPDATE bike SET state='RESERVED' WHERE tenant=? AND bike=? AND state='AVAILABLE'", tenant, bike);
        if (got == 0) throw new Refused(409, "BIKE_NOT_READY", Retry.DO_NOT_RETRY, "이 자전거는 빌릴 수 없어요");
        int no = (Integer) region.get("rentals") + 1;
        db.update("UPDATE region SET rentals=? WHERE tenant=?", no, tenant);
        db.update("INSERT INTO rental(tenant,rental,rider,bike,request_key,command,state,started_ms) VALUES(?,?,?,?,?,?,'UNLOCKING',?)",
                tenant, "R" + no, rider, bike, key, "C" + no, clock.now().toEpochMilli());
        return find(tenant, "R" + no, false);
    }
    //#endregion

    @Transactional
    public Rental deviceSaid(String tenant, String command, String outcome) {
        var r = db.query("SELECT * FROM rental WHERE tenant=? AND command=? FOR UPDATE", RENTAL, tenant, command).stream().findFirst().orElseThrow(() -> new Refused(404, "NO_COMMAND", Retry.DO_NOT_RETRY, "모르는 명령이에요"));
        if (!r.state().equals("UNLOCKING") && !r.state().equals("UNKNOWN")) return r;     // 같은 결과가 또 왔어요
        boolean opened = outcome.equals("UNLOCKED");
        move(tenant, r, opened ? "RIDING" : "FAILED", opened ? "RIDING" : "AVAILABLE");
        return find(tenant, r.rental(), false);
    }

    /** 30초 동안 답이 없으면 모름으로 둬요. 자전거는 아무에게도 안 줘요. */
    @Scheduled(fixedDelay = 100)
    @Transactional
    public void markUnknown() {
        long limit = clock.now().minusSeconds(30).toEpochMilli();
        db.update("UPDATE bike b SET state='UNKNOWN' WHERE EXISTS (SELECT 1 FROM rental r WHERE r.tenant=b.tenant AND r.bike=b.bike AND r.state='UNLOCKING' AND r.started_ms < ?)", limit);
        db.update("UPDATE rental SET state='UNKNOWN' WHERE state='UNLOCKING' AND started_ms < ?", limit);
    }

    //#region giveBack
    @Transactional
    public Rental giveBack(String tenant, String rider, String id, Instant lockedAt, String station) {
        var r = mine(tenant, rider, id, true);
        if (r.returnedAt() != null) {
            if (!r.returnedAt().equals(lockedAt) || (station != null && !station.equals(r.station()))) throw new Refused(409, "RETURN_CONFLICT", Retry.CHECK_STATUS, "이미 다른 내용으로 반납됐어요");
            return r;
        }
        if (!r.state().equals("RIDING")) throw new Refused(409, "NOT_RIDING", Retry.CHECK_STATUS, "타고 있는 대여가 아니에요");
        if (lockedAt.isBefore(r.startedAt()) || lockedAt.isAfter(clock.now().plusSeconds(120))) throw new Refused(422, "BAD_EVIDENCE", Retry.DO_NOT_RETRY, "잠근 시각을 받아들일 수 없어요");
        //#region commit
        db.update("""
            UPDATE rental SET returned_ms=?, returned_station=?
            WHERE tenant=? AND rental=?""", lockedAt.toEpochMilli(),
                station, tenant, id);
        move(tenant, r, "RETURNED", "AVAILABLE");
        pay(tenant, id, rider, lockedAt, station);     // 같은 트랜잭션이에요
        return find(tenant, id, false);
        //#endregion
    }
    private void pay(String tenant, String rental, String rider, Instant at, String station) {
        if (rewardsDown) throw new IllegalStateException("지급 코드가 고장 났어요");
        boolean may = !at.isBefore(MAY), old = at.isBefore(CUT);
        String unpaid = !may ? null : station == null ? "NEEDS_STATION" : DESIGNATED.contains(tenant + "/" + station) ? null : "NOT_ELIGIBLE";
        db.update("UPDATE rental SET unpaid=? WHERE tenant=? AND rental=?", unpaid, tenant, rental);
        if (unpaid != null) return;
        db.update("INSERT INTO reward_ledger VALUES(?,?,'RETURN',?,?,?)", tenant, rental, rider, old ? "v1" : may ? "v3" : "v2", old ? 200 : 350);
    }
    //#endregion

    @Transactional
    public void found(String tenant, String id, String station, String who, String why) {
        db.update("INSERT INTO ops_action(tenant,who,what,why,at_ms) VALUES(?,?,?,?,?)", tenant, who, id + "의 대여소는 " + station, why, clock.now().toEpochMilli());
        var r = find(tenant, id, true);
        if (station.equals(r.station())) return;
        if (r.returnedAt() == null || r.station() != null) throw new Refused(409, "RETURN_CONFLICT", Retry.CHECK_STATUS, "이 대여의 대여소는 채울 수 없어요");
        db.update("UPDATE rental SET returned_station=? WHERE tenant=? AND rental=?", station, tenant, id);
        if ("NEEDS_STATION".equals(r.unpaid())) pay(tenant, id, r.rider(), r.returnedAt(), station);
    }
    List<String> needStation(String tenant) { return db.queryForList("SELECT rental FROM rental WHERE tenant=? AND unpaid='NEEDS_STATION' ORDER BY rental", String.class, tenant); }

    private void move(String tenant, Rental r, String rental, String bike) {
        db.update("UPDATE rental SET state=? WHERE tenant=? AND rental=?", rental, tenant, r.rental());
        db.update("UPDATE bike SET state=? WHERE tenant=? AND bike=?", bike, tenant, r.bike());
    }
    private Rental find(String tenant, String id, boolean lock) {
        return db.query("SELECT * FROM rental WHERE tenant=? AND rental=?" + (lock ? " FOR UPDATE" : ""), RENTAL, tenant, id).stream().findFirst().orElseThrow(() -> new Refused(404, "NO_RENTAL", Retry.DO_NOT_RETRY, "그런 대여가 없어요"));
    }
    private Rental mine(String tenant, String rider, String id, boolean lock) {
        var r = find(tenant, id, lock);
        if (!r.rider().equals(rider)) throw new Refused(404, "NO_RENTAL", Retry.DO_NOT_RETRY, "그런 대여가 없어요");   // 남의 대여가 있다는 것도 말하지 않아요
        return r;
    }
    public Rental see(String tenant, String rider, String id) { return mine(tenant, rider, id, false); }
    public Reward reward(String tenant, String rental) {
        return db.query("SELECT * FROM reward_ledger WHERE tenant=? AND rental=? AND purpose='RETURN'", (rs, n) -> new Reward("PAID", rs.getInt("points"), rs.getString("policy")), tenant, rental).stream().findFirst().orElseGet(() -> db.query("SELECT unpaid FROM rental WHERE tenant=? AND rental=?", (rs, n) -> new Reward(rs.getString(1) == null ? "NONE" : rs.getString(1), null, rs.getString(1) == null ? null : "v3"), tenant, rental).get(0));
    }
    List<Item> items(String tenant, String rider) {
        return db.query("SELECT * FROM reward_ledger WHERE tenant=? AND rider=? ORDER BY rental", (rs, n) -> new Item(rs.getString("rental"), rs.getString("purpose"), rs.getInt("points"), rs.getString("policy")), tenant, rider);
    }
    List<String> bikes(String tenant, String station) { return db.queryForList("SELECT bike FROM bike WHERE tenant=? AND station=? AND state='AVAILABLE' ORDER BY bike", String.class, tenant, station); }

    @Transactional
    public void region(String tenant, String state, String who, String why) {
        db.queryForMap("SELECT * FROM region WHERE tenant=? FOR UPDATE", tenant);
        db.update("UPDATE region SET state=? WHERE tenant=?", state, tenant);
        db.update("INSERT INTO ops_action(tenant,who,what,why,at_ms) VALUES(?,?,?,?,?)", tenant, who, "지역 " + state, why, clock.now().toEpochMilli());
    }
    List<Action> actions(String tenant) { return db.query("SELECT who, what, why FROM ops_action WHERE tenant=? ORDER BY no", (rs, n) -> new Action(rs.getString(1), rs.getString(2), rs.getString(3)), tenant); }

    /** 필드를 밖에서 바로 바꾸면 스프링이 만든 대리 객체의 필드만 바뀌어요. 그래서 메서드로 받아요. */
    public void breakRewards(boolean down) { rewardsDown = down; }

    /** 실습을 처음부터. A와 B에 같은 번호의 자전거와 이용자를 둬요. */
    @Transactional
    public void reset() {
        for (var t : List.of("ops_action", "reward_ledger", "rental", "bike", "region")) db.update("DELETE FROM " + t);
        for (var t : List.of("A", "B")) {
            db.update("INSERT INTO region VALUES(?,'OPEN',0)", t);
            for (var b : List.of("B17", "B18")) db.update("INSERT INTO bike VALUES(?,?,'S1','AVAILABLE')", t, b);
            for (var u : List.of("U1", "U2")) db.update("INSERT INTO reward_ledger VALUES(?,?,'OPENING',?,'-',1000)", t, "OPEN-" + u, u);
        }
        rewardsDown = false; clock.set(Instant.parse("2026-03-31T14:00:00Z"));
    }
}
