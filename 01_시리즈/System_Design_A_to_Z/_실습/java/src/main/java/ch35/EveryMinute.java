package ch35;

import static lab.Lab.*;

import java.sql.Connection;
import java.util.*;
import java.util.concurrent.*;

/** 서버 세 대가 같은 작업을 주기마다 시작해요. 1분을 0.4초로 줄였어요. 서버의 시계는 0, 60, 120ms씩 어긋나 있어요. */
public class EveryMinute {
    static final int TICK = 400, TIMES = 10;
    interface Job { void tick(Connection c, String me, int period) throws Exception; }
    static void work(Connection c, String me, int period) throws Exception { write(c, "INSERT INTO sent(period, by) VALUES (?, ?)", period, me); }

    static void everyone(Connection c, String me, int period) throws Exception { work(c, me, period); }

    // #region lock
    static void locked(Connection c, String me, int period) throws Exception {
        int mine = write(c, """
            UPDATE lock SET until = now() + interval '10 seconds'
             WHERE name = 'mail' AND until < now()""");
        if (mine == 0) return;                       // 누가 하고 있어요
        work(c, me, period);
        write(c, "UPDATE lock SET until = now() WHERE name = 'mail'");    // 끝났으니 풀어요
    }
    // #endregion
    // #region key
    static void keyed(Connection c, String me, int period) throws Exception {
        int mine = write(c, """
            INSERT INTO runs(job, period, owner, until)
            VALUES ('mail', ?, ?, now() + interval '10 seconds')
            ON CONFLICT DO NOTHING""", period, me);
        if (mine == 1) work(c, me, period);          // 이 주기를 처음 적은 서버만
    }
    // #endregion
    static void fresh(Connection c) throws Exception {
        script(c, "DROP TABLE IF EXISTS sent, lock, runs; CREATE TABLE sent(period int, by text); CREATE TABLE lock(name text PRIMARY KEY, until timestamptz); INSERT INTO lock VALUES ('mail', now()); CREATE TABLE runs(job text, period int, owner text, until timestamptz, done_at timestamptz, PRIMARY KEY (job, period))");
    }
    static void run(String name, Job job) throws Exception {
        try (var c = open()) {
            fresh(c); long start = System.currentTimeMillis() + 300; var all = new ArrayList<Thread>();
            for (int s = 0; s < 3; s++) { String me = "서버" + (s + 1); int late = s * 60;
                all.add(Thread.ofPlatform().start(() -> { try (var x = open()) { one(x, "SELECT 1");
                    for (int p = 1; p <= TIMES; p++) { long at = start + (long) p * TICK + late; Thread.sleep(Math.max(0, at - System.currentTimeMillis())); job.tick(x, me, p); }
                } catch (Exception e) { throw new RuntimeException(e); } })); }
            for (var t : all) t.join();
            say("%s열 번 할 일을 %2s번 했어요. 두 번 이상 한 주기 %s개", pad(name, 18), one(c, "SELECT count(*) FROM sent"), one(c, "SELECT count(*) FROM (SELECT 1 FROM sent GROUP BY period HAVING count(*) > 1) x"));
        }
    }
    // #region finish
    /** 아직 안 끝난 주기를 하나 맡아요. 빠진 주기를 먼저 채워 적고, 임대가 지난 것도 가져와요. */
    static Integer next(Connection c, String me, int now) throws Exception {
        write(c, """
            INSERT INTO runs(job, period)
            SELECT 'mail', g FROM generate_series(
              (SELECT coalesce(max(period), 0) + 1 FROM runs), ?) g
            ON CONFLICT DO NOTHING""", now);
        return one(c, """
            UPDATE runs SET owner = ?, until = now() + interval '1 second'
             WHERE (job, period) = (SELECT job, period FROM runs
                     WHERE done_at IS NULL AND (until IS NULL OR until < now())
                     ORDER BY period LIMIT 1 FOR UPDATE SKIP LOCKED)
            RETURNING period""", me);
    }
    // #endregion
    static void drain(Connection c, String me, int now) throws Exception {
        for (Integer p = next(c, me, now); p != null; p = next(c, me, now)) { work(c, me, p); write(c, "UPDATE runs SET done_at = now() WHERE period = ?", p); }
    }
    static String done(Connection c) throws Exception { return String.valueOf(rows(c, "SELECT DISTINCT period FROM sent ORDER BY 1")); }

    public static void main(String[] a) throws Exception {
        run("저마다 실행", EveryMinute::everyone); run("하는 동안만 잠금", EveryMinute::locked); run("주기를 키로", EveryMinute::keyed);
        try (var c = open()) {
            say("%n[주기 3을 맡은 서버1이 적기만 하고 꺼짐. 주기 5와 6에는 모두 꺼져 있었음]");
            fresh(c);
            for (int p : List.of(1, 2)) keyed(c, "서버1", p);
            write(c, "INSERT INTO runs(job, period, owner, until) VALUES ('mail', 3, '서버1', now())");   // 여기서 꺼짐
            for (int p : List.of(4, 7)) keyed(c, "서버2", p);
            say("주기를 키로만        한 주기 %s", done(c));
            fresh(c);
            for (int p : List.of(1, 2)) drain(c, "서버1", p);
            next(c, "서버1", 3); write(c, "UPDATE runs SET until = now() WHERE period = 3");              // 맡고 꺼짐. 임대가 지남
            drain(c, "서버2", 4); drain(c, "서버2", 7);
            say("끝난 때까지 적기     한 주기 %s", done(c));
        }
    }
}
