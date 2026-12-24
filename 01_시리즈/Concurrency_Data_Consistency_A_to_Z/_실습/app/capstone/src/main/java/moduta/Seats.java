package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.springframework.dao.*;

/** 좌석 예약: 여러 자리를 한꺼번에, 5분 동안만 잡아 둬요. 자리 20개에 60명이 이어 붙은 세 자리씩 달려들어요. */
class Seats {
    static final int SEATS = 20, PEOPLE = 60;
    final Db db; Seats(Db db) { this.db = db; }

    // #region hold
    /** 고른 자리를 모두 잡거나 하나도 안 잡아요. */
    boolean hold(String booking, String member, List<String> seats) {
        return db.tx.execute(s -> {
            int got = db.jdbc.sql("""
                    UPDATE seat SET booking_id = :b, paid = 0,
                        hold_until = CURRENT_TIMESTAMP(6) + INTERVAL '5' MINUTE
                    WHERE show_id = 'S1' AND seat_no IN (:seats) AND paid = 0
                      AND (booking_id IS NULL
                           OR hold_until < CURRENT_TIMESTAMP(6))
                    """).param("b", booking).param("seats", seats).update();
            if (got != seats.size()) { s.setRollbackOnly(); return false; }
            saveBooking(booking, member, seats.size());
            return true;
        });
    }
    // #endregion
    // #region pay
    /** 결제가 끝났을 때 아직 내 자리인지 다시 봐요. 하나라도 아니면 환불할 일이에요. */
    boolean pay(String booking, int count) {
        return db.tx.execute(s -> {
            int mine = db.jdbc.sql("UPDATE seat SET paid = 1 "
                    + "WHERE booking_id = ? AND paid = 0")
                    .param(booking).update();
            if (mine != count) s.setRollbackOnly();
            return mine == count;
        });
    }
    // #endregion
    void saveBooking(String b, String m, int n) { db.jdbc.sql("INSERT INTO booking VALUES (?, ?, ?)").params(b, m, n).update(); }

    /** 틀린 예: 한 자리씩, 비었는지 보고 나서 써요. */
    boolean oneByOne(String booking, String member, List<String> seats) {
        for (String seat : seats) {
            // #region wrong
            boolean free = db.jdbc.sql("SELECT booking_id FROM seat "
                    + "WHERE show_id = 'S1' AND seat_no = ?").param(seat)
                    .query((r, i) -> r.getString(1) == null).single();
            if (!free) return false;                     // 앞에 잡은 자리는?
            db.jdbc.sql("UPDATE seat SET booking_id = ? "
                    + "WHERE show_id = 'S1' AND seat_no = ?")
                    .params(booking, seat).update();
            // #endregion
        }
        saveBooking(booking, member, seats.size()); return true;
    }
    void fresh() throws Exception { db.run("transfer.sql"); for (int i = 1; i <= SEATS; i++) db.jdbc.sql("INSERT INTO seat VALUES ('S1', ?, NULL, NULL, 0)").param(seat(i)).update(); }
    static String seat(int i) { return String.format("A%02d", i); }

    interface Try { boolean hold(String b, String m, List<String> seats); }
    /** 성공이라고 들은 예약 수, 자리를 다 갖지 못한 예약 수, 주인 없이 묶인 자리 수, 다시 한 횟수. */
    int[] rush(Try how) throws Exception {
        fresh(); var again = new AtomicInteger(); var ok = new AtomicInteger(); var go = new CountDownLatch(1); var random = new Random(5);
        try (var people = Executors.newFixedThreadPool(20)) {
            for (int p = 1; p <= PEOPLE; p++) {
                String me = "M" + p; int from = 1 + random.nextInt(SEATS - 2); var seats = new ArrayList<>(List.of(seat(from), seat(from + 1), seat(from + 2))); Collections.shuffle(seats, random);
                people.submit(() -> { go.await(); for (int i = 0; i < 10; i++) try { if (how.hold("B-" + me, me, seats)) ok.incrementAndGet(); return null; } catch (PessimisticLockingFailureException deadlock) { again.incrementAndGet(); Thread.sleep(ThreadLocalRandom.current().nextInt(30)); } return null; });
            }
            go.countDown();
        }
        int broken = db.jdbc.sql("SELECT COUNT(*) FROM booking b WHERE b.seat_count <> (SELECT COUNT(*) FROM seat s WHERE s.booking_id = b.booking_id)").query(Integer.class).single();
        int orphan = db.jdbc.sql("SELECT COUNT(*) FROM seat s WHERE s.booking_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM booking b WHERE b.booking_id = s.booking_id)").query(Integer.class).single();
        return new int[]{ok.get(), broken, orphan, again.get()};
    }
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            var s = new Seats(db); var wrong = s.rush(s::oneByOne); var right = s.rush(s::hold);
            say("한 자리씩 보고 쓰기: 성공이라고 들은 예약 %d건 가운데 자리를 잃은 예약 %d건, 주인 없이 묶인 자리 %d개", wrong[0], wrong[1], wrong[2]);
            say("한 번에 모두 잡기: 성공 %d건, 자리를 잃은 예약 %d건, 주인 없이 묶인 자리 %d개, 교착으로 다시 한 횟수 %d", right[0], right[1], right[2], right[3]);
            must(wrong[1] + wrong[2] > 0 && right[1] + right[2] == 0, "예상과 달라요");
            s.fresh(); var two = List.of("A01", "A02"); must(s.hold("B-1", "M1", two), "첫 예약"); must(!s.hold("B-2", "M2", List.of("A02", "A03")), "아직 M1 것");
            db.jdbc.sql("UPDATE seat SET hold_until = CURRENT_TIMESTAMP(6) - INTERVAL '1' MINUTE WHERE booking_id = 'B-1'").update();   // 5분이 지났어요
            boolean m2 = s.hold("B-2", "M2", List.of("A02", "A03")), late = s.pay("B-1", 2), paid = s.pay("B-2", 2);
            say("5분이 지나 M2가 A02를 잡은 뒤, 늦게 끝난 M1의 결제: %s, M2의 결제: %s, A01의 결제 표시 %d", late ? "받음" : "자리 없음, 환불", paid ? "받음" : "자리 없음", db.jdbc.sql("SELECT paid FROM seat WHERE seat_no = 'A01'").query(Integer.class).single());
            must(m2 && !late && paid, "늦은 결제");
        });
    }
}
