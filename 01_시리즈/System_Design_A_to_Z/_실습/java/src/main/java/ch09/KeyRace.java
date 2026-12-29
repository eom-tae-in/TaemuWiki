package ch09;

import static lab.Lab.*;

import java.sql.*;
import java.util.concurrent.*;

/** 같은 키의 두 요청이 거의 동시에 왔을 때. "찾아보고 없으면 넣기"와 "넣어 보고 실패하면 찾기"를 견줘요. */
public class KeyRace {
    static final CyclicBarrier together = new CyclicBarrier(2);

    // #region look
    static String lookThenInsert(Connection c, String who) throws Exception {
        boolean seen = one(c, "SELECT 1 FROM loose WHERE k = 'K1'") != null;   // 1. 있나 찾아보고
        together.await();                                                      //    (둘 다 여기까지 옴)
        if (seen) return "찾음";
        write(c, "INSERT INTO loose(k, ride) VALUES ('K1', ?)", "R-" + who);   // 2. 없으니 넣어요
        return "새로 만듦 R-" + who;
    }
    // #endregion

    // #region insert
    static String insertThenLook(Connection c, String who, long think, boolean fail) throws Exception {
        c.setAutoCommit(false);
        long t = System.nanoTime();
        int mine = write(c, "INSERT INTO strict(k, ride) VALUES ('K1', ?) ON CONFLICT DO NOTHING", "R-" + who);
        long waited = (System.nanoTime() - t) / 1_000_000;
        if (mine == 1) Thread.sleep(think);                                    // 자전거를 확보하는 시간
        String ride = one(c, "SELECT ride FROM strict WHERE k = 'K1'");
        if (fail) { c.rollback(); return who + "  실패해서 되돌림"; }
        c.commit();
        return "%s  %s %s (기다림 %s)".formatted(who, mine == 1 ? "새로 만듦" : "찾음", ride, waited < 50 ? "없음" : "있음");
    }
    // #endregion

    static void race(String title, boolean firstFails) throws Exception {
        say("[%s]", title);
        try (var c = open()) { script(c, "DROP TABLE IF EXISTS strict; CREATE TABLE strict(k text PRIMARY KEY, ride text)"); }
        try (var a = open(); var b = open(); var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> insertThenLook(a, "1번", 400, firstFails));
            Thread.sleep(100);                                                 // 1번이 넣고 아직 커밋하지 않은 때
            var two = pool.submit(() -> insertThenLook(b, "2번", 0, false));
            say("  %s", one.get()); say("  %s", two.get());
        }
    }

    public static void main(String[] x) throws Exception {
        say("[찾아보고 없으면 넣기]");
        try (var c = open()) { script(c, "DROP TABLE IF EXISTS loose; CREATE TABLE loose(k text, ride text)"); }
        try (var a = open(); var b = open(); var pool = Executors.newFixedThreadPool(2)) {
            var one = pool.submit(() -> lookThenInsert(a, "1번")); var two = pool.submit(() -> lookThenInsert(b, "2번"));
            say("  %s", one.get()); say("  %s", two.get());
        }
        try (var c = open()) { say("  K1의 대여 %d건", (Long) one(c, "SELECT count(*) FROM loose")); }
        race("넣어 보고 실패하면 찾기", false);
        race("먼저 온 쪽이 되돌리면", true);
    }
}
