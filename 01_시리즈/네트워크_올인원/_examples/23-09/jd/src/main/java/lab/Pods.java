package lab;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.zaxxer.hikari.*;

/** Pod가 늘 때 DB에 생기는 일을 봐요. 한 프로그램 안에 풀을 여러 개 만들어 Pod 여러 개를 흉내 내요. DB가 보기에는 똑같아요.
 *  jd Pods start 16 10 2    Pod 16개가 풀 10개씩 열고, 다 뜬 뒤에 2개가 더 뜰 때
 *  jd Pods work 10 4 8 16   풀 10개씩인 Pod가 4개, 8개, 16개일 때의 처리량과 걸린 시간
 *  jd Pods hot 10 4 8 16    모두가 같은 줄 하나를 고칠 때
 *  jd Pods sort 10 20       모두가 20만 줄을 줄 세울 때(메모리를 보려고)
 *  jd Pods quiet 12 10 200  Pod 12개가 초마다 요청 200개를 나눠 받을 때, 붙어 있는 연결과 일하는 연결의 수
 *  jd Pods idle 100 1000    쉬는 연결이 100개, 1,000개일 때 DB가 쓰는 메모리
 *  jd Pods rush 1000        연결 1,000개를 한꺼번에 열 때 */
class Pods {
    static HikariConfig conf(int size) { var h = Two.conf("db", size); h.setConnectionTimeout(5000); return h; }

    public static void main(String[] a) throws Exception {
        int[] n = Arrays.stream(a).skip(1).mapToInt(Integer::parseInt).toArray();
        switch (a[0]) { case "start" -> start(n[0], n[1], n[2]); case "work", "hot", "sort" -> work(a[0], n); case "idle" -> idle(n); case "quiet" -> quiet(n[0], n[1], n[2]); case "rush" -> rush(n[0]); }
        System.exit(0);
    }

    static void start(int pods, int size, int more) throws Exception {
        var up = new ArrayList<HikariDataSource>();
        for (int i = 0; i < pods; i++) up.add(new HikariDataSource(conf(size)));
        Thread.sleep(3000);
        var full = new TreeMap<Integer, Integer>(); int sum = 0;
        for (var p : up) { int k = p.getHikariPoolMXBean().getTotalConnections(); full.merge(k, 1, Integer::sum); sum += k; }
        System.out.printf("Pod %d개 × 풀 %d개 = %d개를 바람, 실제로는 %d개%n", pods, size, pods * size, sum);
        full.descendingMap().forEach((k, v) -> System.out.printf("  연결 %2d개를 얻은 Pod %d개%n", k, v));
        for (int i = 1; i <= more; i++) {
            try { new HikariDataSource(conf(size)); System.out.println("  더 띄운 Pod: 됨"); }
            catch (Exception e) { Throwable t = e; while (t.getCause() != null) t = t.getCause(); System.out.println("  더 띄운 Pod: 못 뜸, " + t.getMessage()); }
        }
        Thread.sleep(1000);
    }

    static void work(String how, int[] n) throws Exception {
        for (int i = 1; i < n.length; i++) {
            int all = n[0] * n[i]; var on = new AtomicBoolean(true); var go = new CountDownLatch(all); var times = new ConcurrentLinkedQueue<Long>(); var ts = new ArrayList<Thread>();
            for (int k = 0; k < all; k++) ts.add(Thread.startVirtualThread(() -> {
                try (var c = DriverManager.getConnection(Two.url("db")); var s = c.createStatement()) {
                    go.countDown(); go.await(); var r = ThreadLocalRandom.current();
                    while (on.get()) { long t = System.nanoTime();
                        if (how.equals("hot")) s.executeUpdate("UPDATE seat SET x = x + 1 WHERE id = 1");
                        else if (how.equals("sort")) { try (var q = s.executeQuery("SELECT id FROM ride ORDER BY x, id DESC LIMIT 100000, 1")) { q.next(); } }
                        else { int from = r.nextInt(190_000); try (var q = s.executeQuery("SELECT sum(x) FROM ride WHERE id BETWEEN " + from + " AND " + (from + 5000))) { q.next(); } }
                        times.add(System.nanoTime() - t); }
                } catch (Exception e) { go.countDown(); System.out.println(e.getMessage()); } }));
            go.await(); Thread.sleep(2000); times.clear(); long t0 = System.nanoTime(); Thread.sleep(5000); double sec = (System.nanoTime() - t0) / 1e9; var got = times.stream().mapToLong(x -> x).sorted().toArray(); if (how.equals("sort")) try (var root = Two.root("db"); var s = root.createStatement(); var r = s.executeQuery("SELECT avg(max_memory_used) / 1024 FROM information_schema.processlist WHERE user = 'app'")) { r.next(); System.out.printf("줄 세우는 연결 %d개  DB가 센 메모리는 가장 많을 때 하나에 %,.0fKB%n", all, r.getDouble(1)); }
            on.set(false); for (var t : ts) t.join();
            System.out.printf("Pod %3d개  연결 %4d개  초마다 %,6.0f번  가운데 %5.0fms  99%% %5.0fms%n", n[i], all, got.length / sec, got[got.length / 2] / 1e6, got[got.length * 99 / 100] / 1e6);
        }
    }

    static void idle(int[] n) throws Exception {
        var held = new ConcurrentLinkedQueue<Connection>();
        try (var root = Two.root("db"); var s = root.createStatement()) {
            for (int k : n) {
                int need = k - held.size(); var ts = new ArrayList<Thread>();
                for (int i = 0; i < need; i++) { ts.add(Thread.startVirtualThread(() -> { try { held.add(DriverManager.getConnection(Two.url("db").replace("2000", "30000"))); } catch (Exception e) { System.out.println(e.getMessage()); } })); Thread.sleep(2); }
                for (var t : ts) t.join();
                Thread.sleep(1000);
                try (var r = s.executeQuery("SELECT avg(memory_used) / 1024 FROM information_schema.processlist WHERE user = 'app'")) { r.next(); System.out.printf("쉬는 연결 %,5d개  DB가 세는 메모리는 하나에 %.0fKB%n", held.size(), r.getDouble(1)); }
                Thread.sleep(3000);
            }
        }
    }

    static void quiet(int pods, int size, int rate) throws Exception {
        var up = new ArrayList<HikariDataSource>(); for (int i = 0; i < pods; i++) up.add(new HikariDataSource(conf(size)));
        Thread.sleep(3000); var pool = Executors.newVirtualThreadPerTaskExecutor(); var on = new AtomicBoolean(true);
        var feed = Thread.startVirtualThread(() -> { var r = ThreadLocalRandom.current(); while (on.get()) { var p = up.get(r.nextInt(pods)); int from = r.nextInt(190_000);
            pool.submit(() -> { try (var c = p.getConnection(); var s = c.createStatement(); var q = s.executeQuery("SELECT sum(x) FROM ride WHERE id BETWEEN " + from + " AND " + (from + 5000))) { return q.next(); } });
            try { Thread.sleep(0, (int) Math.min(999_999, 1_000_000_000L / rate)); Thread.sleep(1000 / rate); } catch (InterruptedException e) { return; } } });
        Thread.sleep(1000); long sum = 0; int most = 0, conn = 0, k = 100;
        try (var root = Two.root("db"); var s = root.createStatement()) { for (int i = 0; i < k; i++) { try (var r = s.executeQuery("SHOW GLOBAL STATUS WHERE Variable_name IN ('Threads_connected', 'Threads_running')")) { while (r.next()) if (r.getString(1).equals("Threads_running")) { int x = r.getInt(2) - 1; sum += x; most = Math.max(most, x); } else conn = r.getInt(2) - 1; } Thread.sleep(50); } }
        on.set(false); feed.join(); System.out.printf("Pod %d개 × 풀 %d개: 붙어 있는 연결 %d개, 일하는 연결은 평균 %.1f개, 가장 많을 때 %d개%n", pods, size, conn, (double) sum / k, most);
    }

    static void rush(int n) throws Exception {
        var ts = new ArrayList<Thread>(); var go = new CountDownLatch(1); var took = new ConcurrentLinkedQueue<Double>(); var bad = new ConcurrentHashMap<String, Integer>(); var hold = new CountDownLatch(1);
        for (int i = 0; i < n; i++) ts.add(Thread.startVirtualThread(() -> { try { go.await(); long t = System.nanoTime(); try (var c = DriverManager.getConnection(Two.url("db").replace("2000", "30000"))) { took.add((System.nanoTime() - t) / 1e6); hold.await(); } } catch (Exception e) { bad.merge(String.valueOf(e.getMessage()), 1, Integer::sum); } }));
        long t0 = System.nanoTime(); go.countDown(); while (took.size() + bad.values().stream().mapToInt(x -> x).sum() < n) Thread.sleep(5);
        var s = took.stream().mapToDouble(x -> x).sorted().toArray();
        System.out.printf("%d개를 모두 여는 데 %.0fms, 하나에 가운데 %.0fms, 가장 늦은 것 %.0fms%n", n, (System.nanoTime() - t0) / 1e6, s[s.length / 2], s[s.length - 1]); bad.forEach((k, v) -> System.out.println("  실패 " + v + "개: " + k)); hold.countDown();
    }
}
