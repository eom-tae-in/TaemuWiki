package ch24;

import static lab.Lab.*;

import lab.*;

/** 반납과 편지가 늘 함께 있거나 함께 없는지 봐요. 버튼을 두 번 누른 경우와, 도중에 예외가 난 경우예요. */
public class TwiceAndBack {
    static String topic = "lab06-returned";

    public static void main(String[] args) throws Exception {
        try (var pg = new Pg("twice", "returns")) {
            Returns.rent(pg, "A", "R1"); Returns.rent(pg, "A", "R2");
            say("R1 반납 → %s", giveBack(pg, "A", "R1", "E1", false) ? "됨" : "이미 반납했어요");
            say("R1 반납을 한 번 더 → %s", giveBack(pg, "A", "R1", "E9", false) ? "됨" : "이미 반납했어요");
            try { giveBack(pg, "A", "R2", "E2", true); } catch (IllegalStateException e) { say("R2 반납 도중 예외 → 모두 되돌림"); }
            say("대여 표 %s", pg.rows("SELECT ride_id, state FROM ride ORDER BY 1"));
            say("편지함 %s", pg.rows("SELECT event_id, record_key FROM outbox"));
        }
    }

    // #region giveBack
    static boolean giveBack(Pg pg, String tenant, String ride, String eventId,
                            boolean fail) throws Exception {
        return pg.tx(db -> {
            if (!Returns.giveBack(db, tenant, ride)) return false;    // 이미 반납했어요
            String body = Returns.body(eventId, tenant, ride);
            Returns.put(db, topic, eventId, tenant + ":" + ride, body);
            if (fail) throw new IllegalStateException("요금 계산 실패");
            return true;                                              // 여기까지 오면 함께 커밋해요
        });
    }
    // #endregion
}
