import com.sun.management.OperatingSystemMXBean;
import com.zaxxer.hikari.*;
import java.lang.management.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 같은 승인에 병목을 하나씩 심고, 그때마다 어떤 계기판이 움직이는지 봐요. -Xmx160m으로 실행해요. */
public class Signals {
    static final int USERS = 40, POOL = 10; static HikariDataSource pool; static volatile Object keep;
    interface Step { void run(Connection c, int bike) throws Exception; }
    interface Request { void run(int bike) throws Exception; }

    // region faults
    static void normal(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); } }
    static void cpu(int bike) throws Exception { burn(6); normal(bike); }                                           // 앱이 계산을 많이 해요
    static void garbage(int bike) throws Exception { byte[][] junk = new byte[60][]; for (int i = 0; i < 60; i++) junk[i] = new byte[40_000]; keep = junk; normal(bike); }
    static void holdPool(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, bike); Thread.sleep(40); } }      // 연결을 쥔 채 바깥을 불러요
    static void sameRow(int bike) throws Exception { try (Connection c = pool.getConnection()) { hold(c, 0); } }      // 모두가 같은 행을 고쳐요
    static void slowQuery(int bike) throws Exception { try (Connection c = pool.getConnection(); Statement s = c.createStatement()) { s.executeQuery("select count(*) from sig_history where user_id = 'U" + bike + "'"); hold(c, bike); } }
    // endregion
    static void hold(Connection c, int bike) throws SQLException {
        c.setAutoCommit(false);
        try (PreparedStatement q = c.prepareStatement("update sig_bike set version = version + 1 where id = ?")) { q.setInt(1, bike); q.executeUpdate(); }
        try (Statement s = c.createStatement()) { s.execute("select pg_sleep(0.003)"); }                              // 3ms 동안 다른 일도 해요
        c.commit();
    }
    static void burn(int ms) { long end = threadCpu() + ms * 1_000_000L; double x = 1; while (threadCpu() < end) for (int i = 0; i < 500; i++) x = Math.sqrt(x + i); keep = x; }
    static final ThreadMXBean threads = ManagementFactory.getThreadMXBean(); static long threadCpu() { return threads.getCurrentThreadCpuTime(); }
    static long gcMs() { return ManagementFactory.getGarbageCollectorMXBeans().stream().mapToLong(GarbageCollectorMXBean::getCollectionTime).sum(); }

    static void run(String name, Request request, int ms) throws Exception {
        List<Long> times = Collections.synchronizedList(new ArrayList<>()); long end = System.nanoTime() + ms * 1_000_000L;
        var os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean(); long cpu = os.getProcessCpuTime(), gc = gcMs(), start = System.nanoTime();
        ExecutorService ex = Executors.newFixedThreadPool(USERS);
        for (int u = 0; u < USERS; u++) { int me = u; ex.submit(() -> { while (System.nanoTime() < end) { long t = System.nanoTime(); try { request.run(me + 1); times.add(System.nanoTime() - t); } catch (Exception e) { e.printStackTrace(); return null; } Thread.sleep(20); } return null; }); }
        double waiting = 0, active = 0, dbActive = 0, dbLock = 0, dbIdleTx = 0; int n = 0;
        try (Connection c = DriverManager.getConnection(url()); PreparedStatement q = c.prepareStatement("""
                select count(*) filter (where state = 'active' and wait_event_type is null),
                       count(*) filter (where wait_event_type = 'Lock'),
                       count(*) filter (where state like 'idle%') from pg_stat_activity where application_name = 'signals'""")) {
            while (System.nanoTime() < end) {
                Thread.sleep(40); n++; waiting += pool.getHikariPoolMXBean().getThreadsAwaitingConnection(); active += pool.getHikariPoolMXBean().getActiveConnections();
                try (ResultSet r = q.executeQuery()) { r.next(); dbActive += r.getInt(1); dbLock += r.getInt(2); dbIdleTx += r.getInt(3); }
            }
        }
        ex.shutdown(); ex.awaitTermination(10, TimeUnit.SECONDS); double wall = (System.nanoTime() - start) / 1e6; Collections.sort(times);
        if (name.isEmpty()) return;
        System.out.printf("%-18s p50 %4dms  p99 %4dms | 앱 CPU %.1f코어  GC %3.0f%% | 풀 사용 %4.1f/%d  대기 %4.1f명 | DB에서 계산 중 %3.1f  락 대기 %3.1f  놀고 있음 %3.1f%n", name, times.get(times.size() / 2) / 1_000_000, times.get(times.size() * 99 / 100) / 1_000_000,
            (os.getProcessCpuTime() - cpu) / 1e6 / wall, 100.0 * (gcMs() - gc) / wall, active / n, POOL, waiting / n, dbActive / n, dbLock / n, dbIdleTx / n);
    }
    static String url() { return System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab?user=postgres&password=lab"); }

    public static void main(String[] args) throws Exception {
        try (Connection c = DriverManager.getConnection(url()); Statement s = c.createStatement()) {
            s.execute("drop table if exists sig_bike, sig_history; create table sig_bike as select g as id, 0 as version from generate_series(0, 100) g; alter table sig_bike add primary key (id)");
            s.execute("create table sig_history as select g as id, 'U' || g % 5000 as user_id from generate_series(1, 400000) g; analyze sig_history");      // user_id에 인덱스가 없어요
        }
        HikariConfig h = new HikariConfig(); h.setJdbcUrl(url()); h.setMaximumPoolSize(POOL); h.setConnectionTimeout(10_000); h.addDataSourceProperty("ApplicationName", "signals"); pool = new HikariDataSource(h);
        run("", Signals::normal, 3_000);
        run("정상", Signals::normal, 4_000); run("앱의 계산", Signals::cpu, 4_000); run("많은 쓰레기", Signals::garbage, 4_000);
        run("연결을 오래 쥠", Signals::holdPool, 4_000); run("같은 행의 락", Signals::sameRow, 4_000); run("인덱스 없는 쿼리", Signals::slowQuery, 4_000);
        pool.close();
    }
}
