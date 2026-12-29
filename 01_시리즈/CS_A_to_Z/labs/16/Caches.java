import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 캐시 없음, 로컬 캐시, 공유 캐시를 같은 읽기 순서로 견줘요. 앱 인스턴스는 4개예요. */
public class Caches {
    record Entry(String cell, long until) {}
    static final int APPS = 4, USERS = 48, PER_USER = 250; static final long TTL_MS = 1000;
    static final AtomicLong dbReads = new AtomicLong();

    // region paths
    interface Reader { String read(int app, int area) throws Exception; }

    static Reader none(Kit.Pool<Connection> db) {
        return (app, area) -> { dbReads.incrementAndGet(); return db.use(c -> Kit.readArea(c, area)); };
    }
    static Reader local(Kit.Pool<Connection> db) {
        List<Map<Integer, Entry>> memory = new ArrayList<>(); for (int i = 0; i < APPS; i++) memory.add(new ConcurrentHashMap<>());   // 앱마다 따로
        return (app, area) -> {
            Entry e = memory.get(app).get(area); long now = System.currentTimeMillis();
            if (e != null && now < e.until) return e.cell;
            String cell = none(db).read(app, area); memory.get(app).put(area, new Entry(cell, now + TTL_MS)); return cell;
        };
    }
    static Reader shared(Kit.Pool<Connection> db, Kit.Pool<Kit.Redis> redis) {
        return (app, area) -> {
            String key = "map:A:" + area, hit = (String) redis.use(r -> r.call("GET", key));
            if (hit != null) return hit;
            String cell = none(db).read(app, area); redis.use(r -> r.call("SET", key, cell, "PX", "" + TTL_MS)); return cell;
        };
    }
    // endregion

    static void run(String name, Reader reader, int[] order) throws Exception {
        dbReads.set(0); Kit.prepare(); try (Kit.Redis r = new Kit.Redis()) { r.call("FLUSHDB"); }
        // 구역마다 버전이 언제 바뀌었는지 적어 둬요. 응답이 얼마나 낡았는지 재는 자예요
        List<List<Long>> changedAt = new ArrayList<>(); for (int i = 0; i < Kit.AREAS; i++) changedAt.add(new CopyOnWriteArrayList<>(List.of(0L)));
        AtomicBoolean stop = new AtomicBoolean(); int[] writes = Kit.skewed(100_000, 7);
        Thread writer = Thread.ofPlatform().start(() -> {
            try (Connection c = Kit.db(); Statement s = c.createStatement()) {
                for (int k = 0; !stop.get(); k++) {
                    int a = writes[k]; c.setAutoCommit(false);
                    s.executeUpdate("update map_bike set status = case status when 'AVAILABLE' then 'HELD' else 'AVAILABLE' end where area = " + a + " and bike_id = 'B" + (k % Kit.BIKES + 1) + "'");
                    s.executeUpdate("update map_area set version = version + 1 where area = " + a);
                    c.commit(); changedAt.get(a).add(System.nanoTime()); Thread.sleep(20);          // 1초에 50번쯤 상태가 바뀌어요
                }
            } catch (Exception e) { e.printStackTrace(); }
        });
        long[] ms = new long[order.length]; AtomicInteger stale = new AtomicInteger(); AtomicLong oldest = new AtomicLong(); long start = System.nanoTime();
        try (var users = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int u = 0; u < USERS; u++) { int me = u; users.submit(() -> {
                for (int k = 0; k < PER_USER; k++) {
                    int n = k * USERS + me, area = order[n]; long t = System.nanoTime();
                    long seen = Kit.version(reader.read(n % APPS, area)); ms[n] = System.nanoTime() - t;
                    List<Long> times = changedAt.get(area);
                    if (seen < times.size() && times.get((int) seen) < t) { stale.incrementAndGet(); oldest.accumulateAndGet((t - times.get((int) seen)) / 1_000_000, Math::max); }
                    Thread.sleep(10);
                }
                return null; }); }
        }
        double sec = (System.nanoTime() - start) / 1e9; stop.set(true); writer.join(); Arrays.sort(ms);
        System.out.printf("%-12s 초당 %,6.0f건  DB 조회 %,6d번 (%5.1f%%)  중앙값 %5.2fms  p99 %6.2fms  낡은 응답 %4.1f%%, 가장 낡은 것 %4dms%n", name, order.length / sec, dbReads.get(),
            100.0 * dbReads.get() / order.length, ms[ms.length / 2] / 1e6, ms[ms.length * 99 / 100] / 1e6, 100.0 * stale.get() / order.length, oldest.get());
    }

    public static void main(String[] args) throws Exception {
        int[] order = Kit.skewed(USERS * PER_USER, 42);
        var db = new Kit.Pool<>(10, Kit::db); var redis = new Kit.Pool<>(16, Kit.Redis::new);
        long top = Arrays.stream(order).filter(a -> a == 0).count();
        System.out.printf("조회 %,d번, 앱 %d개, 구역 %d개. 가장 인기 있는 구역이 %.0f%%를 차지해요. TTL %d초%n", order.length, APPS, Kit.AREAS, 100.0 * top / order.length, TTL_MS / 1000);
        run("(예열)", none(db), Arrays.copyOf(order, order.length));
        run("캐시 없음", none(db), order); run("로컬 캐시", local(db), order); run("공유 캐시", shared(db, redis), order);
    }
}
