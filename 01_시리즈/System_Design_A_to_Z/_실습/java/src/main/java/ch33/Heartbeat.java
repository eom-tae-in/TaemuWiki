package ch33;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 3초 걸리는 일을 1초 임대로 맡아요. 작업자 나는 0.1초마다 "만료됐나?"를 봐요. 시계는 DB의 것 하나만 써요. */
public class Heartbeat {
    // #region lease
    static boolean take(Connection c, String me) throws Exception {
        return write(c, """
            UPDATE job SET owner = ?, until = now() + interval '1 second'
             WHERE id = 1 AND done = false
               AND (until IS NULL OR until < now())""", me) == 1;
    }
    static boolean extend(Connection c, String me) throws Exception {
        return write(c, """
            UPDATE job SET until = now() + interval '1 second'
             WHERE id = 1 AND owner = ? AND until > now()""", me) == 1;
    }
    // #endregion
    enum Beat { NONE, ALWAYS, WHEN_MOVING }
    /** stuckAt: 이 걸음에서 일이 영영 멈춰요. dieAt: 이 걸음에서 프로그램째 꺼져요. 일은 0.3초짜리 열 걸음 */
    static void run(String name, Beat beat, int stuckAt, int dieAt) throws Exception {
        try (var c = open(); var back = Executors.newScheduledThreadPool(1)) {
            script(c, "DROP TABLE IF EXISTS job; CREATE TABLE job(id int PRIMARY KEY, owner text, until timestamptz, done boolean DEFAULT false); INSERT INTO job(id) VALUES (1)");
            check(take(c, "가"), "가가 먼저"); long t0 = System.nanoTime();
            var step = new AtomicInteger(); var alive = new AtomicBoolean(true); var finished = new AtomicBoolean();
            var work = Thread.ofVirtual().start(() -> { try (var x = open()) {
                for (int s = 1; s <= 10; s++) { Thread.sleep(300); if (s == dieAt) { alive.set(false); return; } if (s == stuckAt) Thread.sleep(60_000); step.set(s); }
                finished.set(true); alive.set(false); write(x, "UPDATE job SET done = true WHERE id = 1 AND owner = '가'");
            } catch (Exception e) { /* 멈춤 */ } });
            var seen = new AtomicInteger(-1); var hb = open();
            if (beat != Beat.NONE) back.scheduleAtFixedRate(() -> { try {
                if (!alive.get()) return; int now = step.get();
                if (beat == Beat.ALWAYS || seen.getAndSet(now) != now) extend(hb, "가");
            } catch (Exception e) { /* 다음에 */ } }, 300, 330, TimeUnit.MILLISECONDS);
            double taken = -1;
            try (var x = open()) { while ((System.nanoTime() - t0) / 1e9 < 6 && !(Boolean) one(x, "SELECT done FROM job")) { if (take(x, "나")) { taken = (System.nanoTime() - t0) / 1e9; break; } Thread.sleep(100); } }
            Thread.sleep(finished.get() || !alive.get() || stuckAt > 0 ? 0 : 2300);
            String what = taken < 0 ? (finished.get() ? "안 넘어감. 가가 끝냄" : "6초가 지나도 안 넘어감") : "%.0f초쯤 나에게 넘어감%s".formatted(taken, finished.get() ? ". 가도 끝까지 함" : "");
            say("%s%s", pad(name, 32), what); work.interrupt(); back.shutdownNow(); hb.close();
        }
    }
    public static void main(String[] a) throws Exception {
        run("연장 없음, 가는 멀쩡함", Beat.NONE, 0, 0); run("0.3초마다 연장, 가는 멀쩡함", Beat.ALWAYS, 0, 0); run("0.3초마다 연장, 가가 꺼짐", Beat.ALWAYS, 0, 4);
        run("0.3초마다 연장, 가의 일이 멈춤", Beat.ALWAYS, 4, 0); run("일이 나아갈 때만 연장, 멈춤", Beat.WHEN_MOVING, 4, 0);
        System.exit(0);
    }
}
