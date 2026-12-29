import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/**
 * 가상 사고를 작게 다시 만들어요. 세 가지 원인을 켜고 끄면서 무엇이 무엇을 일으켰는지 봐요.
 *   지도 갱신 멈춤: 지도에 보이는 '빌릴 수 있는 자전거' 목록이 옛것으로 굳어요
 *   느린 통계: 통계 조회가 승인과 같은 연결 풀을 오래 붙잡아요
 *   재전송: 앱이 0.5초 안에 답을 못 받으면 같은 멱등 키로 다시 보내요
 */
public class Incident {
    static final int POOL = 5, BIKES = 600, PER_SECOND = 40;
    static final BlockingQueue<Connection> pool = new LinkedBlockingQueue<>(), statsOnly = new LinkedBlockingQueue<>();
    static volatile boolean mapStuck, slowStats, running, split; static volatile List<Integer> map = List.of();
    static final AtomicInteger sent = new AtomicInteger(), again = new AtomicInteger(), late = new AtomicInteger(), wasted = new AtomicInteger(), ok = new AtomicInteger(), gaveUp = new AtomicInteger(), knows = new AtomicInteger(), keys = new AtomicInteger();
    static final Queue<Double> waits = new ConcurrentLinkedQueue<>();

    interface Work<T> { T run(Connection c) throws Exception; }
    static <T> T borrow(Work<T> w) throws Exception {
        long at = System.nanoTime(); var c = pool.take(); waits.add((System.nanoTime() - at) / 1e6);
        try { return w.run(c); } finally { c.setAutoCommit(true); pool.add(c); }
    }
    // region stats
    /** 통계는 0.4초 걸려요. 전용 연결을 나눠 줬으면 그쪽만 쓰고, 아니면 승인과 같은 풀을 써요 */
    static Object stats() throws Exception {
        var from = split ? statsOnly : pool; var c = from.take();
        try (var s = c.createStatement()) { return s.execute("select count(*), pg_sleep(0.4) from inc_approval"); } finally { from.add(c); }
    }
    // endregion

    // region approve
    /** 승인 규칙은 최소 버전과 같아요. 사고 내내 이 코드는 바뀌지 않아요 */
    static String approve(int key, int bike) throws Exception {
        return borrow(c -> {
            c.setAutoCommit(false);
            if (Approve.run(c, "insert into inc_idem values (?, null) on conflict do nothing", key) == 0) { var old = Approve.row(c, "select approval_id from inc_idem where key = ?", key); c.commit(); return "R" + old.get(0); }
            if (Approve.run(c, "update inc_bike set status = 'HELD', version = version + 1 where id = ? and status = 'AVAILABLE'", bike) == 0) { c.rollback(); return "409"; }
            var id = Approve.row(c, "insert into inc_approval (bike) values (?) returning id", bike).get(0);
            Approve.run(c, "update inc_idem set approval_id = ?::int where key = ?", id, key); c.commit(); return "R" + id;
        });
    }
    // endregion

    static final ExecutorService server = Executors.newVirtualThreadPerTaskExecutor();
    // region rider
    /** 사용자 한 명: 지도에서 고르고, 누르고, 답이 없으면 같은 키로 다시 보내요. 이미 나간 자전거면 다른 것을 골라요 */
    static void rider() {
        try {
            for (int pick = 0; pick < 5; pick++) {
                var seen = map; int bike = seen.get(ThreadLocalRandom.current().nextInt(seen.size())), key = keys.incrementAndGet();
                String answer = null;
                for (int t = 0; t < 4 && answer == null; t++) {
                    sent.incrementAndGet(); if (t > 0) again.incrementAndGet();
                    var f = server.submit(() -> approve(key, bike));                    // 앱이 포기해도 서버의 일은 계속돼요
                    try { answer = f.get(500, TimeUnit.MILLISECONDS); } catch (TimeoutException e) { late.incrementAndGet(); }
                }
                if (answer == null) { gaveUp.incrementAndGet(); return; }
                if (!answer.equals("409")) { ok.incrementAndGet(); knows.incrementAndGet(); return; }
                wasted.incrementAndGet();                                               // 지도에는 있었는데 이미 나갔어요
            }
            gaveUp.incrementAndGet();
        } catch (Exception e) { e.printStackTrace(); }
    }
    // endregion

    static void setup() throws Exception {
        borrow(c -> { try (var s = c.createStatement()) { s.execute("drop table if exists inc_bike, inc_approval, inc_idem; create table inc_bike as select g as id, 'AVAILABLE' as status, 7 as version from generate_series(1, " + BIKES + ") g; alter table inc_bike add primary key (id); create table inc_approval (id int generated always as identity primary key, bike int not null); create table inc_idem (key int primary key, approval_id int)"); } return null; });
        refresh(); reset(); knows.set(0);
    }
    static void reset() { for (var a : List.of(sent, again, late, wasted, ok, gaveUp)) a.set(0); waits.clear(); }
    static void refresh() throws Exception { map = borrow(c -> { try (var s = c.createStatement(); var r = s.executeQuery("select id from inc_bike where status = 'AVAILABLE'")) { var l = new ArrayList<Integer>(); while (r.next()) l.add(r.getInt(1)); return l; } }); }
    static void every(long ms, Callable<?> job) { Thread.ofVirtual().start(() -> { while (running) try { job.call(); Thread.sleep(ms); } catch (Exception e) { e.printStackTrace(); } }); }
    static double p99() { var w = waits.stream().sorted().toList(); return w.isEmpty() ? 0 : w.get((int) (w.size() * 0.99)); }

    /** 초마다 40명이 누르게 하고, 한 구간이 끝날 때마다 숫자를 적어요 */
    static void run(int seconds, IntConsumer2 each) throws Exception {
        running = true;
        every(500, () -> { if (!mapStuck) refresh(); return 0; });
        for (int i = 0; i < 12; i++) every(5, () -> { if (slowStats) stats(); return 0; });
        for (int sec = 1; sec <= seconds; sec++) {
            for (int i = 0; i < PER_SECOND; i++) { Thread.ofVirtual().start(Incident::rider); Thread.sleep(1000 / PER_SECOND); }
            each.accept(sec);
        }
        running = false; slowStats = false; Thread.sleep(2500);
    }
    interface IntConsumer2 { void accept(int second) throws Exception; }
    static String counts() { return String.format("%5d %6d %6d %8d %7d %10.0fms", ok.get(), sent.get(), again.get(), wasted.get(), gaveUp.get(), p99()); }
    static String safe() throws Exception {
        var r = borrow(c -> Approve.row(c, "select count(*), count(*) - count(distinct bike) from inc_approval"));
        return r.get(0) + "건, 그중 사용자가 모르는 것 " + (Integer.parseInt(r.get(0)) - knows.get()) + "건, 두 번 승인된 자전거 " + r.get(1) + "대";
    }

    public static void main(String[] args) throws Exception {
        for (int i = 0; i < POOL; i++) pool.add(Pebble.connect());
        System.out.println("초당 " + PER_SECOND + "명, 연결 " + POOL + "개, 앱의 제한 시간 0.5초\n\n[1] 초마다 본 사고. 4초부터 7초까지 지도 갱신이 멈추고 통계가 느려져요. 8초에 통계를 끄고 지도를 다시 갱신해요");
        System.out.println("  초     성공   보냄 재전송 헛걸음(409) 포기   풀 대기 p99");
        setup();
        run(10, sec -> { System.out.printf("  %2d초 %s%s%n", sec, counts(), sec == 4 ? "   ← 사고 시작" : sec == 8 ? "   ← 완화" : ""); reset(); if (sec == 3) { mapStuck = true; slowStats = true; } if (sec == 7) { slowStats = false; mapStuck = false; } });
        System.out.println("  끝난 뒤 DB: 승인 " + safe());
        System.out.println("\n[2] 원인을 하나씩만 켜 봐요 (5초씩)\n  켠 것                 성공   보냄 재전송 헛걸음(409) 포기   풀 대기 p99");
        for (var m : new String[][] {{"아무것도 안 켬", "", ""}, {"지도 갱신 멈춤만", "map", ""}, {"느린 통계만", "", "stats"}, {"둘 다", "map", "stats"}, {"둘 다, 풀은 나눔", "map", "stats"}}) {
            split = m[0].endsWith("나눔"); if (split) for (int i = 0; i < 2; i++) statsOnly.add(pool.take());     // 다섯 개를 셋과 둘로 나눠요
            setup(); mapStuck = !m[1].isEmpty(); slowStats = !m[2].isEmpty();
            run(5, s -> { }); mapStuck = false;
            System.out.println("  " + m[0] + " ".repeat(20 - m[0].chars().map(x -> x > 0x1100 ? 2 : 1).sum()) + counts() + "   승인 " + safe());
        }
        System.exit(0);
    }
}
