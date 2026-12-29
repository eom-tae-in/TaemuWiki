import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 지도 조회가 몰리는 동안 승인은 어떻게 될까요? 같은 풀, 나눈 풀, 나눈 풀 + 캐시를 견줘요. 정확성과 지연을 따로 봐요. */
public class Isolation {
    static final int HOT_BIKES = 60, RIVALS = 5;                     // 자전거 60대를 저마다 5명이 동시에 노려요

    static void run(String name, boolean flood, boolean split, boolean cache) throws Exception {
        Kit.prepare();
        try (Connection c = Kit.db(); Statement s = c.createStatement()) { s.execute("drop table if exists hold; create table hold (id bigserial primary key, area int, bike_id text, user_id text)"); }
        // region pools
        var mapPool = new Kit.Pool<>(split ? 7 : 10, Kit::db);           // 연결은 모두 합쳐 10개
        var approvePool = split ? new Kit.Pool<>(3, Kit::db) : mapPool;
        // endregion
        Map<Integer, String> memory = new ConcurrentHashMap<>(); long[] filled = new long[Kit.AREAS]; ReentrantLocks locks = new ReentrantLocks();
        AtomicBoolean stop = new AtomicBoolean(); AtomicInteger maps = new AtomicInteger(), mapFail = new AtomicInteger();
        var users = Executors.newVirtualThreadPerTaskExecutor(); int[] order = Kit.skewed(200_000, 3); AtomicInteger next = new AtomicInteger();
        Kit.Work<Connection, String> slowMap = c -> { c.createStatement().execute("select pg_sleep(0.02)"); return "x"; };      // 20ms 걸리는 지도 쿼리
        if (flood) for (int i = 0; i < 400; i++) users.submit(() -> {
            while (!stop.get()) {
                int area = order[next.getAndIncrement() % order.length];
                try {
                    if (!cache) mapPool.use(1000, slowMap);
                    else if (System.currentTimeMillis() - filled[area] > 1000) synchronized (locks.of(area)) {
                        if (System.currentTimeMillis() - filled[area] > 1000) { mapPool.use(1000, slowMap); filled[area] = System.currentTimeMillis(); }
                    }
                    maps.incrementAndGet(); Thread.sleep(cache ? 5 : 0);
                } catch (TimeoutException e) { mapFail.incrementAndGet(); }
            }
            return null; });
        Thread.sleep(500); maps.set(0); mapFail.set(0); long begin = System.nanoTime();
        List<Long> times = Collections.synchronizedList(new ArrayList<>()); AtomicInteger ok = new AtomicInteger(), conflict = new AtomicInteger(), gaveUp = new AtomicInteger();
        List<Future<?>> all = new ArrayList<>();
        for (int b = 1; b <= HOT_BIKES; b++) {
            String bike = "B" + b;
            for (int u = 0; u < RIVALS; u++) { String user = "U" + u; all.add(users.submit(() -> {
                long t = System.nanoTime();
                try {
                    boolean won = approvePool.use(1000, c -> {
                        c.setAutoCommit(false);
                        try {
                            boolean mine = LostEvent.approve(c, 0, bike).equals("201");
                            if (mine) c.createStatement().executeUpdate("insert into hold (area, bike_id, user_id) values (0, '" + bike + "', '" + user + "')");
                            c.commit(); return mine;
                        } finally { c.rollback(); c.setAutoCommit(true); }
                    });
                    (won ? ok : conflict).incrementAndGet();
                } catch (TimeoutException e) { gaveUp.incrementAndGet(); }
                times.add(System.nanoTime() - t); return null; })); }
            Thread.sleep(40);
        }
        for (Future<?> f : all) f.get();
        double sec = (System.nanoTime() - begin) / 1e9; stop.set(true); users.shutdown(); users.awaitTermination(5, TimeUnit.SECONDS);
        String doubled; try (Connection c = Kit.db(); ResultSet r = c.createStatement().executeQuery("select count(*) from (select bike_id from hold group by bike_id having count(*) > 1) x")) { r.next(); doubled = r.getString(1); }
        Collections.sort(times); if (name.isEmpty()) return;                                      // 예열
        System.out.printf("%-22s 승인 %2d, 409 %3d, 시간 초과 %3d | 승인 지연 중앙값 %4dms, p99 %4dms | 두 번 승인된 자전거 %s대 | 지도 초당 %,6.0f건, 실패 %d%n", name, ok.get(), conflict.get(), gaveUp.get(),
            times.get(times.size() / 2) / 1_000_000, times.get(times.size() * 99 / 100) / 1_000_000, doubled, maps.get() / sec, mapFail.get());
    }
    static final class ReentrantLocks { final Object[] l = new Object[Kit.AREAS]; ReentrantLocks() { Arrays.setAll(l, i -> new Object()); } Object of(int i) { return l[i]; } }

    public static void main(String[] args) throws Exception {
        System.out.println("DB 연결은 모두 합쳐 10개, 지도 손님 400명, 자전거 60대를 5명씩 노려요");
        run("", false, false, false); run("지도 조회가 없을 때", false, false, false); run("몰림, 같은 풀", true, false, false); run("몰림, 풀을 나눔(7+3)", true, true, false); run("몰림, 나눔 + 캐시", true, true, true);
    }
}
