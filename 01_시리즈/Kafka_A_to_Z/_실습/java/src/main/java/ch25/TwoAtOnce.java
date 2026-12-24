package ch25;

import static lab.Lab.*;

import java.util.*;
import java.util.concurrent.*;
import lab.*;
import lab.Rewards.Event;

/** B06: 서버 두 대가 같은 순간에 같은 지급을 처리해요. */
public class TwoAtOnce {
    public static void main(String[] args) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            try (var pg = new Pg("look_first")) {
                pg.run("CREATE TABLE payout (tenant_id text, ride_id text, points int)");
                var bothLooked = new CyclicBarrier(2);
                Callable<Boolean> server = () -> pg.tx(db -> {
                    // #region look
                    boolean paid = !Pg.rows(db, """
                        SELECT 1 FROM payout
                        WHERE tenant_id = 'A' AND ride_id = 'R1'""").isEmpty();
                    bothLooked.await();                  // 둘 다 "아직 없네"를 본 순간이에요
                    if (!paid) Pg.run(db, "INSERT INTO payout VALUES ('A', 'R1', 200)");
                    // #endregion
                    return !paid;
                });
                var a = pool.submit(server); var b = pool.submit(server); a.get(); b.get();
                say("먼저 조회하고 넣기 → 지급 %d건", pg.number("SELECT count(*) FROM payout"));
            }
            try (var pg = new Pg("two", "rewards")) {
                say("고유 키에 맡기기");
                say("  앞 서버가 커밋 → 뒤 서버 %s", second(pg, pool, "R1", true, Event.of("A", "R1", "E1b", 200, 1)));
                say("  앞 서버가 되돌림 → 뒤 서버 %s", second(pg, pool, "R2", false, Event.of("A", "R2", "E2b", 200, 2)));
                say("  B 지역의 R1 → 뒤 서버 %s", second(pg, pool, "R3", true, Event.of("B", "R1", "E3b", 200, 3)));
                say("  같은 지급인데 900점 → 뒤 서버 %s", second(pg, pool, "R4", true, Event.of("A", "R4", "E4b", 900, 4)));
                say("  지급 원장 %s", pg.rows("SELECT tenant_id || ':' || ride_id, points FROM payout ORDER BY 1"));
                say("  충돌 %s", pg.rows("SELECT event_id, reason FROM conflict"));
            }
            try (var pg = new Pg("rush", "rewards")) {                          // 우연한 순서로 많이
                var gate = new CyclicBarrier(2); var tally = new ConcurrentSkipListMap<String, Integer>();
                Callable<Void> server = () -> { for (int i = 1; i <= 300; i++) { gate.await(); tally.merge(Rewards.apply(pg, Event.of("A", "R" + i, "E" + i + "-" + Thread.currentThread().threadId(), 200, i)), 1, Integer::sum); } return null; };
                var a = pool.submit(server); var b = pool.submit(server); a.get(); b.get();
                say("300건을 두 서버가 동시에 → %s%n  지급 %d건, 원장 합계 %,d점, 잔액 %,d점", tally, pg.number("SELECT count(*) FROM payout"), pg.number("SELECT sum(points) FROM payout"), pg.number("SELECT points FROM balance"));
            }
        }
    }

    /** 앞 서버가 ride를 지급하고 0.3초 뒤에 끝내요. 그 사이 뒤 서버가 처리해요. */
    static String second(Pg pg, ExecutorService pool, String ride, boolean commit, Event late) throws Exception {
        try (var first = pg.open()) {
            first.setAutoCommit(false);
            Rewards.apply(first, Event.of("A", ride, "E-" + ride, 200, 0));
            var result = pool.submit(() -> { long from = System.nanoTime(); String r = Rewards.apply(pg, late); return r + ((System.nanoTime() - from) / 1_000_000 > 200 ? " (기다렸다가)" : " (바로)"); });
            Thread.sleep(300);
            if (commit) first.commit(); else first.rollback();
            return result.get();
        }
    }
}
