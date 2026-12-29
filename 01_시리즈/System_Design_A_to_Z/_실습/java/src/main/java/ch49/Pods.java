package ch49;

import static lab.Lab.*;

import com.zaxxer.hikari.*;
import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 대여 서버(Pod)의 수와 한 대의 연결 풀을 따로 바꿔요. DB는 CPU 두 개로 묶었어요. 서버 한 대는 스레드 묶음 하나와 풀 하나로 흉내 내요. */
public class Pods {
    static final int A_RATE = 700, B_RATE = 40, SECONDS = 4, THREADS = 10;
    record Way(String title, int pods, int pool, boolean fair) {}
    record Seen(char region, double queue, double query, double total, boolean ok) {}

    /** 서버 한 대. 스레드는 셋씩 넉넉히 두고, 기다리는 요청은 줄에 서요. */
    static final class Pod implements AutoCloseable {
        final HikariDataSource db; final ExecutorService forA, forB;
        Pod(String url, int size, boolean fair) {
            // #region fair
            forA = !fair ? Executors.newFixedThreadPool(THREADS)
                : new ThreadPoolExecutor(3, 3, 0, TimeUnit.SECONDS,
                    new ArrayBlockingQueue<>(10));                // 줄도 열 명까지만
            forB = !fair ? forA : Executors.newFixedThreadPool(2);   // A가 못 쓰는 자리
            // #endregion
            var c = new HikariConfig(); c.setJdbcUrl(url); c.setMaximumPoolSize(size); c.setMinimumIdle(size);
            c.setConnectionTimeout(2_000); c.setInitializationFailTimeout(-1); db = new HikariDataSource(c);
        }
        // #region work
        Seen rent(char region, long due) {
            long asked = 0, got = 0; boolean ok = false;
            try {
                Thread.sleep(30);                                // DB 말고 다른 일 30ms
                asked = System.nanoTime();
                try (var c = db.getConnection()) {               // 풀에서 연결을 빌려요
                    got = System.nanoTime();
                    one(c, """
                        SELECT sum(hashtext(i::text))::text
                          FROM generate_series(1, 30000) i""");  // DB의 CPU 몇 ms
                }
                ok = true;
            } catch (SQLException | InterruptedException e) { got = System.nanoTime(); }
            long done = System.nanoTime();
            return new Seen(region, ms(asked, got), ms(got, done), ms(due, done), ok);
        }
        // #endregion
        public void close() { forA.shutdownNow(); forB.shutdownNow(); db.close(); }
    }
    static double ms(long a, long b) { return (b - a) / 1e6; }

    static void run(java.sql.Connection look, String url, Way way) throws Exception {
        var pods = new ArrayList<Pod>();
        for (int i = 0; i < way.pods; i++) pods.add(new Pod(url, way.pool, way.fair));
        Thread.sleep(1200);                                      // 풀이 다 차기를 기다려요
        var seen = new ConcurrentLinkedQueue<Seen>(); var next = new AtomicInteger(); int in = 0;
        long start = System.nanoTime(), end = start + SECONDS * 1_000_000_000L; int all = (A_RATE + B_RATE) * SECONDS, every = (A_RATE + B_RATE) / B_RATE;
        for (int i = 0; i < all; i++) {
            long due = start + i * 1_000_000_000L / (A_RATE + B_RATE); char region = i % every == 0 ? 'B' : 'A';
            while (System.nanoTime() < due) Thread.sleep(0, 200_000);
            var pod = pods.get(i % way.pods);
            try { (region == 'A' ? pod.forA : pod.forB).submit(() -> seen.add(pod.rent(region, due))); }
            catch (RejectedExecutionException full) { seen.add(new Seen(region, 0, 0, 0, false)); }
        }
        long left = end - System.nanoTime(); if (left > 0) Thread.sleep(left / 1_000_000);
        var now = List.copyOf(seen);                             // 4초가 끝난 때까지 끝낸 것만 세요
        long ok = now.stream().filter(Seen::ok).count(); long using = one(look, "SELECT count(*) FROM pg_stat_activity WHERE backend_type = 'client backend' AND pid <> pg_backend_pid()");
        say("%s %3d %5d %6d  %5.0f/s  %6.0fms %7.0fms %7.0fms  %5d", pad(way.title, 14), way.pods, way.pool, using, ok / (double) SECONDS,
            pct(now, Seen::queue, 50, 'A'), pct(now, Seen::query, 50, 'A'), pct(now, Seen::total, 95, 'B'), now.size() - ok);
        for (var p : pods) p.close();
        Thread.sleep(300);
    }
    static double pct(List<Seen> s, java.util.function.ToDoubleFunction<Seen> f, double p, char region) {
        var v = s.stream().filter(x -> x.region == region && x.ok).map(x -> f.applyAsDouble(x)).toList(); return v.isEmpty() ? Double.NaN : percentile(v, p);
    }

    public static void main(String[] a) throws Exception {
        boolean mid = a.length > 0; String url = mid ? System.getenv("BOUNCER_URL") : pgUrl();
        var look = open();
        say("DB의 CPU 2개, max_connections %s. 목표 초당 %d건(A %d, B %d)", (String) one(look, "SHOW max_connections"), A_RATE + B_RATE, A_RATE, B_RATE);
        say("              서버  풀   DB연결  끝낸 속도  풀 대기   DB 안    B의 p95  실패");
        run(look, url, new Way("(데우기)", 2, 10, false));
        for (var w : mid ? List.of(new Way("중간 풀 16", 12, 10, false)) : List.of(
            new Way("서버만 늘림", 1, 10, false), new Way("", 2, 10, false), new Way("", 4, 10, false), new Way("", 8, 10, false), new Way("", 12, 10, false),
            new Way("풀만 바꿈", 8, 1, false), new Way("", 8, 2, false), new Way("", 8, 5, false), new Way("지역별 자리", 8, 2, true))) run(look, url, w);
        System.exit(0);
    }
}
