package ch51;

import static kit.Kit.*;

import java.sql.Connection;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import kit.Ride;

/** 반납 번호 하나로 다섯 곳을 차례로 물어, 처음으로 비는 곳을 찾아요. 기준 코드는 그대로 켜고, 고장은 일부러 내요. */
public class Trail {
    static final Instant NOW = Ride.CUT.plus(Duration.ofMinutes(30));
    static final Connection VIEW = h2("view51"); static final Map<String, Integer> SCREEN = new HashMap<>();
    static Ride ride;

    record Stop(String name, boolean arrived, String seen) { }
    static String or(String v, String none, String some) { return v == null ? none : some; }
    //#region stops
    static List<Stop> follow(String id) {
        var at = ask(ride.rental, """
                SELECT at_ms FROM rental WHERE rental_id = ?""", id);
        var late = ask(ride.rental, """
                SELECT at_ms FROM outbox
                WHERE NOT delivered AND rental_id = ?""", id);
        var paid = ask(ride.rewards, """
                SELECT points FROM reward_ledger WHERE rental_id = ?""", id);
        var listed = one(VIEW, """
                SELECT points FROM point_view WHERE rental_id = ?""", id);
        boolean shown = SCREEN.containsKey(id);
        return List.of(
                new Stop("반납", at != null, or(at, "기록 없음", "저장됨")),
                new Stop("전달", at != null && late == null, late != null
                        ? age(late) : or(at, "보낼 것 없음", "보냄")),
                new Stop("지급", paid != null, or(paid, "없음", paid + "점")),
                new Stop("목록", listed != null, or(listed, "아직", listed + "점")),
                new Stop("화면", shown, shown ? "보임" : "옛 화면"));
    }
    //#endregion
    static String ask(org.springframework.jdbc.core.JdbcTemplate db, String q, String id) { var r = db.queryForList(q, Long.class, id); return r.isEmpty() || r.getFirst() == null ? null : r.getFirst().toString(); }
    static String age(String ms) { return Duration.between(Instant.ofEpochMilli(Long.parseLong(ms)), NOW).toMinutes() + "분째 대기"; }
    static void back(String id, int minutesAgo) { ride.returns.close("A", id, "E-" + id, NOW.minus(Duration.ofMinutes(minutesAgo))); }
    static void list(String id) { write(VIEW, "INSERT INTO point_view VALUES(?, 300)", id); }

    public static void main(String[] args) {
        sql(VIEW, "CREATE TABLE point_view(rental_id varchar(9) PRIMARY KEY, points int)");
        try (var r = new Ride()) {
            ride = r; for (int i = 2; i <= 6; i++) r.rental.update("INSERT INTO rental(tenant,rental_id,rider,bike) VALUES('A',?,'U1','B17')", "R" + i);
            for (var id : List.of("R1", "R3", "R4", "R5")) { back(id, 20); if (!id.equals("R3")) r.relay.deliver("A", "E-" + id); } back("R6", 12);
            r.credits.post(r.pending.find("A", "E-R3").orElseThrow());     // 지급은 됐는데 확인 표시를 못 남김
            for (var id : List.of("R1", "R3", "R5")) list(id); SCREEN.put("R1", 300); SCREEN.put("R3", 300);
            int[] w = {8, 10, 14, 7, 7, 9, 24}; row(w, "번호", "반납", "전달", "지급", "목록", "화면", "먼저 볼 곳");
            for (var id : List.of("R1", "R2", "R6", "R4", "R5", "R3")) { var s = follow(id); var cells = new java.util.ArrayList<Object>(List.of(id)); s.forEach(x -> cells.add(x.seen()));
                boolean paid = s.get(2).arrived(); var first = s.stream().filter(x -> !x.arrived()).findFirst().map(Stop::name).orElse("없음"); cells.add(first.equals("전달") && paid ? "전달의 확인 표시" : first); row(w, cells.toArray()); }
        }
    }
}
