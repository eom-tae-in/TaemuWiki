package ch49;

import static kit.Kit.*;

import kit.Ride;
import ride.delivery.Relay;

/** 기준 코드를 고치지 않고 켜서, 때마다 다섯 곳을 나란히 세요. F01, F02, F03의 근거예요. */
public class Moments {
    static final int[] W = {34, 8, 10, 8, 8, 8};
    static String of(Ride r, String tenant, org.springframework.jdbc.core.JdbcTemplate db, String table, String more) { return db.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE tenant = ? " + more, Integer.class, tenant) + "건"; }
    static void show(Ride r, String when, String t) { row(W, when, of(r, t, r.rental, "rental", "AND at_ms IS NOT NULL"), of(r, t, r.rental, "outbox", "AND NOT delivered"), of(r, t, r.rewards, "inbox", ""), of(r, t, r.rewards, "reward_ledger", ""), "%,d".formatted(r.balance(t))); }
    public static void main(String[] args) {
        try (var r = new Ride()) {
            row(W, "때", "반납", "미확인", "수신", "지급", "잔액"); show(r, "A 반납 전", "A");
            r.returns.close("A", "R1", "E1", Ride.BEFORE); show(r, "A 반납 직후", "A"); r.returns.close("B", "R1", "E1", Ride.CUT);
            r.relay.deliver("A", "E1"); show(r, "A 보상 뒤", "A"); show(r, "  같은 때의 B(번호가 같은 R1, E1)", "B"); r.relay.deliver("B", "E1"); show(r, "B 보상 뒤", "B");
            r.reset(); say(""); r.rental.update("INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms) VALUES('A','E1','OTHER','U2','B2',0)");
            say("[반납 저장이 실패] %s", attempt(() -> r.returns.close("A", "R1", "E1", Ride.BEFORE)).split(";")[0].replaceAll("PreparedStatementCallback.*", "보낼 일의 번호가 겹침")); r.rental.update("DELETE FROM outbox"); show(r, "  실패한 뒤", "A"); r.returns.close("A", "R1", "E1", Ride.BEFORE); show(r, "  처음부터 다시 반납", "A");
            var off = new Relay(r.pending, e -> { throw new IllegalStateException("보상이 멈춤"); });
            say("[보상이 실패] %s", attempt(() -> off.deliver("A", "E1"))); show(r, "  실패한 뒤", "A"); r.relay.deliver("A", "E1"); show(r, "  전달만 다시", "A");
        }
    }
}
