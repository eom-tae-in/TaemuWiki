package ch55;

import static lab.Lab.*;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 두 지역의 위치가 들어와요. A에 행사가 열려 열 배가 몰려요. 줄을 함께 쓸 때와 나눌 때, 모두 저장할 때와 최신만 남길 때를 견줘요.
 * 위치마다 "이 사람이 대여소 옆에 왔나?"도 봐서 알림을 만들어요. 늦게 온 위치와 겹쳐 온 위치가 섞여 있어요.
 */
public class Places {
    static final int A = 12_000, B = 1_200, SECONDS = 5;                     // 초당 위치 수. A도 평소에는 1,200
    record Spot(char region, int person, long seen, int x, boolean oldNews) { String who() { return region + "-" + person; } }
    enum Way {
        ONE("줄 하나, 온 차례대로", false, false), SPLIT("지역마다 줄", true, false), LATEST("지역마다, 최신만", true, true);
        final String title; final boolean split, latest; Way(String t, boolean s, boolean l) { title = t; split = s; latest = l; }
    }

    /** 지역 하나의 줄. */
    static final class Queue {
        final LinkedBlockingQueue<Spot> all = new LinkedBlockingQueue<>(); final Map<String, Spot> newest = new LinkedHashMap<>(); final boolean latest; long merged = 0;
        Queue(boolean latest) { this.latest = latest; }
        // #region merge
        /** 한 사람의 자리는 하나. 더 새로운 위치가 오면 줄 안의 것을 바꿔요 */
        synchronized void put(Spot s) {
            if (!latest) { all.add(s); return; }
            var old = newest.get(s.who());
            if (old == null || old.seen < s.seen) newest.put(s.who(), s);
            if (old != null) merged++;                   // 저장할 것이 하나 줄었어요
        }
        // #endregion
        synchronized List<Spot> take(int max) {
            var out = new ArrayList<Spot>();
            if (!latest) { all.drainTo(out, max); return out; }
            for (var it = newest.values().iterator(); it.hasNext() && out.size() < max; ) { out.add(it.next()); it.remove(); }
            return out;
        }
        synchronized int size() { return latest ? newest.size() : all.size(); }
    }

    // #region save
    /** 최신 위치. 더 새로운 것만 덮어요 */
    static final String SAVE = """
        INSERT INTO latest (person, seen, x) VALUES (?, ?, ?)
        ON CONFLICT (person) DO UPDATE SET seen = EXCLUDED.seen, x = EXCLUDED.x
         WHERE latest.seen < EXCLUDED.seen""";
    // #endregion
    // #region notice
    /** 한 사람, 한 대여소, 하루에 한 번. 30초 넘게 묵은 위치로는 알리지 않아요 */
    static boolean notice(Connection c, Spot s, long now) throws SQLException {
        if (s.x != 0 || now - s.seen > 30_000) return false;     // x가 0이면 대여소 옆
        return write(c, """
            INSERT INTO notices (person, station, day) VALUES (?, 7, current_date)
            ON CONFLICT DO NOTHING""", s.who()) == 1;
    }
    // #endregion

    static void run(Way way, HikariDataSource db) throws Exception {
        try (var c = db.getConnection()) { script(c, "TRUNCATE latest, notices"); }
        var a = new Queue(way.latest); var b = way.split ? new Queue(way.latest) : a; var stop = new AtomicBoolean();
        var late = Map.of('A', new ConcurrentLinkedQueue<Double>(), 'B', new ConcurrentLinkedQueue<Double>()); var wrote = new LongAdder(); var sent = new LongAdder(); var naive = new LongAdder(); var passed = new HashSet<String>();
        try (var crew = Executors.newFixedThreadPool(2)) {
            for (var q : List.of(a, b)) crew.submit(() -> {                              // 저장하는 작업자 둘. 한 줄이면 둘이 함께, 나누면 하나씩
                try (var c = db.getConnection()) {
                    while (!stop.get()) {
                        var batch = q.take(20); if (batch.isEmpty()) { Thread.sleep(2); continue; }
                        for (var s : batch) {
                            write(c, SAVE, s.who(), s.seen, s.x); wrote.increment(); long now = System.currentTimeMillis();
                            if (s.x == 0) naive.increment(); if (notice(c, s, now)) sent.increment();
                            if (!s.oldNews) late.get(s.region).add((now - s.seen) / 1000.0);
                        }
                    }
                } catch (Exception e) { e.printStackTrace(); }
            });
            var luck = new Random(55); long start = System.nanoTime(); int every = (A + B) / B; long until;
            for (int i = 0; i < (A + B) * SECONDS; i++) {
                until = start + i * 1_000_000_000L / (A + B); while (System.nanoTime() < until) Thread.sleep(0, 100_000);
                char region = i % every == 0 ? 'B' : 'A'; int person = luck.nextInt(region == 'A' ? 6_000 : 600); long now = System.currentTimeMillis();
                boolean old = luck.nextInt(50) == 0;                                       // 쉰에 하나는 40초 전의 위치
                var s = new Spot(region, person, old ? now - 40_000 : now, luck.nextInt(old ? 2 : 20), old);
                if (s.x == 0 && !old) passed.add(s.who());
                var q = region == 'A' ? a : b; q.put(s); if (luck.nextInt(20) == 0) q.put(s);         // 스물에 하나는 겹쳐 와요
            }
            int left = way.split ? a.size() + b.size() : a.size(); stop.set(true); crew.shutdown(); crew.awaitTermination(5, TimeUnit.SECONDS);
            say("  %s%s%s%s%,d건", pad(way.title, 24), pad("%.2f초".formatted(percentile(new ArrayList<>(late.get('A')), 95)), 10), pad("%.2f초".formatted(percentile(new ArrayList<>(late.get('B')), 95)), 10),
                pad("%,d건".formatted(wrote.sum()), 12), left);
            if (way == Way.LATEST) try (var c = db.getConnection()) {
                String twice = String.valueOf((Object) one(c, "SELECT count(*) FROM (SELECT person FROM notices GROUP BY person HAVING count(*) > 1) t"));
                say("\n[지역마다 최신만 남긴 줄에서 만든 알림]");
                say("  대여소 옆이라는 위치 %,d건. 그대로 보내면 %,d통", naive.sum(), naive.sum());
                say("  묵은 위치를 빼고 하루 한 번만: %,d통, 두 번 받은 사람 %s명", sent.sum(), twice);
                say("  대여소 옆을 지난 사람은 %,d명. %,d명은 그 위치가 합쳐졌거나 아직 줄에 있어서 못 봄", passed.size(), passed.size() - sent.sum());
            }
        }
    }
    public static void main(String[] args) throws Exception {
        try (var db = pool(4)) {
            try (var c = db.getConnection()) { script(c, "DROP TABLE IF EXISTS latest, notices; CREATE TABLE latest (person text PRIMARY KEY, seen bigint NOT NULL, x int NOT NULL); CREATE TABLE notices (person text, station int, day date, PRIMARY KEY (person, station, day))"); }
            say("[위치가 초당 %,d건(A %,d, B %d)씩 %d초. 저장하는 작업자 둘]", A + B, A, B, SECONDS);
            say("  %s%s%s%s%s", pad("방법", 24), pad("A의 늦음", 10), pad("B의 늦음", 10), pad("저장", 12), "끝났을 때 밀린 것");
            for (var w : Way.values()) run(w, db);
        }
    }
}
