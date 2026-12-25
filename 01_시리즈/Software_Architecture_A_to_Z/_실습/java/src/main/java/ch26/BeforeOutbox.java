package ch26;

import static kit.Kit.*;

import kit.Ride;

/** 기준 코드에서 보낼 일을 적기 직전에 충돌을 만들어요. 같은 사건 번호 E1을 다른 대여가 먼저 썼어요. */
public class BeforeOutbox {
    public static void main(String[] args) {
        try (var r = new Ride()) {
            r.rental.update("INSERT INTO rental(tenant,rental_id,rider,bike,event_id,at_ms) VALUES('A','R9','U9','B9','E1',?)", Ride.BEFORE.toEpochMilli());
            r.rental.update("INSERT INTO outbox(tenant,event_id,rental_id,rider,bike,at_ms) VALUES('A','E1','R9','U9','B9',?)", Ride.BEFORE.toEpochMilli());
            show(r, "시작"); 
            say("R1을 E1으로 반납 → %s", attempt(() -> r.returns.close("A", "R1", "E1", Ride.BEFORE)).replaceAll(":.*(?=$)", "").replaceAll("실패", "실패(" + kind(r) + ")"));
            show(r, "실패한 뒤");
            r.returns.close("A", "R1", "E7", Ride.BEFORE); show(r, "새 번호 E7으로 다시");
        }
    }
    static String kind(Ride r) { try { r.returns.close("A", "R1", "E1", Ride.BEFORE); return ""; } catch (Exception e) { return e.getClass().getSimpleName(); } }
    static void show(Ride r, String when) {
        String open = r.rental.queryForObject("SELECT COUNT(*) FROM rental WHERE tenant='A' AND rental_id='R1' AND at_ms IS NULL", Integer.class) == 1 ? "타는 중" : "반납됨";
        say("%s R1은 %s, 보낼 일 %s", pad(when, 20), open, r.rental.queryForList("SELECT event_id || '(' || rental_id || ')' FROM outbox WHERE tenant='A' ORDER BY event_id", String.class));
    }
}
