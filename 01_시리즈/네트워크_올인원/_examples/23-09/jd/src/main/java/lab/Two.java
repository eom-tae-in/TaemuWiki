package lab;

import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import com.zaxxer.hikari.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.LazyConnectionDataSourceProxy;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** DB가 둘일 때와 앞에 프록시가 있을 때를 봐요. 주 서버는 db, 복제본은 replica, 프록시는 proxy예요.
 *  jd Two share db plain    앱의 연결 200개로 일할 때 DB에 생기는 연결의 수. db 대신 proxy, plain(조회) 대신 tx(20ms 걸리는 거래)나 var(세션 변수)
 *  jd Two hop               프록시를 거치면 조회 하나가 얼마나 늦어지나
 *  jd Two inside            거래 안의 첫 조회에 어느 서버가 답하나(프록시를 거쳐서)
 *  jd Two lag 초 [wait]      0.2초마다 주 서버에 쓰고 복제본에서 언제 보이는지. wait를 붙이면 그 글까지 기다렸다 읽기
 *  jd Two route             스프링이 읽기 전용 거래만 복제본으로 보내는지
 *  jd Two turn 초 [evict]    0.2초마다 쓰는 동안 주 서버가 바뀔 때. evict를 붙이면 읽기 전용 오류가 난 연결을 버리기 */
class Two {
    static String url(String host) { return "jdbc:mariadb://" + host + "/shop?user=app&password=pw&connectTimeout=2000"; }
    static long start = System.nanoTime(); static double now() { return (System.nanoTime() - start) / 1e9; }
    static HikariConfig conf(String host, int size) { var h = new HikariConfig(); h.setJdbcUrl(url(host)); h.setMaximumPoolSize(size); h.setConnectionTimeout(3000); return h; }

    public static void main(String[] a) throws Exception {
        switch (a[0]) { case "share" -> share(a[1], a[2]); case "hop" -> hop(); case "inside" -> inside(); case "lag" -> lag(Integer.parseInt(a[1]), a.length > 2); case "route" -> route(); case "turn" -> turn(Integer.parseInt(a[1]), a.length > 2); }
        System.exit(0);
    }

    /** 앱 사용자로 DB에 붙어 있는 연결의 수. 앱에서 바로 온 것이나 프록시에서 온 것만 세요 */
    static int seen(Connection root, boolean proxy) throws SQLException { try (var s = root.createStatement(); var r = s.executeQuery("SELECT count(*) FROM information_schema.processlist WHERE user = 'app' AND host " + (proxy ? "NOT " : "") + "LIKE '10.0.10.87%'")) { r.next(); return r.getInt(1); } }
    static Connection root(String host) throws SQLException { return DriverManager.getConnection("jdbc:mariadb://" + host + "/shop?user=root&password=pw"); }

    static void share(String host, String how) throws Exception {
        try (var db = root("db"); var re = root("replica")) { Db.run(db, "CREATE OR REPLACE TABLE seat(id INT PRIMARY KEY, x INT)", "INSERT INTO seat SELECT seq, 0 FROM seq_0_to_199");
            var on = new AtomicBoolean(true); var ready = new CountDownLatch(200); var done = new LongAdder(); var bad = new ConcurrentHashMap<String, Integer>(); var all = new ArrayList<Thread>();
            for (int i = 0; i < 200; i++) { int me = i; all.add(Thread.startVirtualThread(() -> { try (var c = DriverManager.getConnection(url(host)); var s = c.createStatement()) {
                    if (how.equals("var")) s.execute("SELECT @me := " + me);
                    if (how.equals("tx")) c.setAutoCommit(false);
                    ready.countDown(); Thread.sleep(me % 140); while (on.get()) { if (how.equals("tx")) { s.execute("UPDATE seat SET x = x + 1 WHERE id = " + me); Thread.sleep(20); c.commit(); } else s.executeQuery("SELECT 1 FROM t").next(); done.increment(); Thread.sleep(80 + me % 40); } }
                catch (Exception e) { bad.merge(e.getMessage(), 1, Integer::sum); ready.countDown(); } })); }
            ready.await(); Thread.sleep(1500); int most = 0; long n0 = done.sum(); for (int i = 0; i < 20; i++) { most = Math.max(most, seen(db, host.equals("proxy")) + seen(re, host.equals("proxy"))); Thread.sleep(100); } long n = done.sum() - n0; on.set(false); for (var t : all) t.join();
            System.out.printf("%-5s %-5s  앱의 연결 200  DB의 연결 %3d  한 일 %,d번%s%n", host, how, most, n, bad.isEmpty() ? "" : "  오류 " + bad); }
    }

    static void hop() throws Exception {
        for (int round = 0; round < 2; round++) for (String host : new String[]{"db", "proxy"}) try (var c = DriverManager.getConnection(url(host))) { double t = 0; for (int i = 0; i < 200; i++) t += Db.ms(() -> Db.one(c, "SELECT 1 FROM t")) / 200; if (round == 1) System.out.printf("%-6s 조회 한 번 %.2fms%n", host, t); }
    }

    static void inside() throws Exception {
        try (var c = DriverManager.getConnection(url("proxy")); var s = c.createStatement()) { c.setAutoCommit(false); try (var r = s.executeQuery("SELECT @@server_id FROM t")) { r.next(); System.out.println("거래 안의 첫 조회: " + (r.getInt(1) == 1 ? "주 서버" : "복제본") + "에서 답함"); } c.commit(); }
    }

    static void lag(int secs, boolean wait) throws Exception {
        try (var w = DriverManager.getConnection(url("db")); var r = DriverManager.getConnection(url("replica")); var root = root("db")) { Db.run(w, "CREATE OR REPLACE TABLE ride(id INT PRIMARY KEY, state VARCHAR(10))"); Thread.sleep(500); start = System.nanoTime();
            int n = 0, miss = 0; double worst = 0;
            while (now() < secs) { int id = ++n; Db.run(w, "INSERT INTO ride VALUES (" + id + ", 'RENTED')"); double t0 = now(); String gtid; try (var s = w.createStatement(); var q = s.executeQuery("SELECT @@last_gtid")) { q.next(); gtid = q.getString(1); }
                if (wait) Db.one(r, "SELECT MASTER_GTID_WAIT('" + gtid + "', 20)");
                boolean first = Db.one(r, "SELECT * FROM ride WHERE id = " + id) == 1; double shown = now() - t0; if (!first) { miss++; while (Db.one(r, "SELECT * FROM ride WHERE id = " + id) == 0) Thread.sleep(20); shown = now() - t0; }
                if (shown > worst + 0.3) { worst = shown; System.out.printf("%5.1f초에 쓴 글: %s %.1f초 뒤에 보임%n", t0, first ? "처음 읽기에" : "없다가", shown); } worst = Math.max(worst, shown); Thread.sleep(200); }
            System.out.printf("쓰고 바로 읽은 %d번 가운데 없던 것 %d번, 가장 늦게 보인 것 %.1f초%n", n, miss, worst); }
    }

    static void route() throws Exception {
        try (var main = new HikariDataSource(conf("db", 3)); var copy = new HikariDataSource(conf("replica", 3))) { var lazy = new LazyConnectionDataSourceProxy(main); lazy.setReadOnlyDataSource(copy);
            var db = new JdbcTemplate(lazy);
            for (boolean only : new boolean[]{false, true}) { var tx = new TransactionTemplate(new JdbcTransactionManager(lazy)); tx.setReadOnly(only); double t = 0; int id = 0;
                for (int i = 0; i < 30; i++) { double one = Db.ms(() -> tx.execute(s -> db.queryForObject("SELECT @@server_id FROM t", Integer.class))); if (i >= 10) t += one / 20; } id = tx.execute(s -> db.queryForObject("SELECT @@server_id FROM t", Integer.class));
                System.out.printf("%-12s %s에서 답함, %.1fms%n", only ? "읽기 전용 거래" : "보통 거래", id == 1 ? "주 서버" : "복제본", t); }
            System.out.printf("거래 없이      %s에서 답함%n", db.queryForObject("SELECT @@server_id FROM t", Integer.class) == 1 ? "주 서버" : "복제본"); }
    }

    /** 읽기 전용이라는 오류(1290)가 나면 그 연결을 버리게 해요 */
    public static class Evict implements SQLExceptionOverride { public Override adjudicate(SQLException e) { return e.getErrorCode() == 1290 ? Override.MUST_EVICT : Override.CONTINUE_EVICT; } }

    static void turn(int secs, boolean evict) throws Exception {
        var h = conf("db", 3); if (evict) h.setExceptionOverrideClassName(Evict.class.getName());
        try (var pool = new HikariDataSource(h)) { var db = new JdbcTemplate(pool); start = System.nanoTime(); String was = ""; int bad = 0; double first = -1, last = -1;
            while (now() < secs) { double t = now(); String s; try { db.update("INSERT INTO log(at) VALUES (now(3))"); s = "됨: " + (db.queryForObject("SELECT @@server_id", Integer.class) == 1 ? "처음의 주 서버" : "새 주 서버"); }
                catch (Exception e) { bad++; if (first < 0) first = t; last = t; var c = e; while (c.getCause() instanceof Exception x) c = x; s = "안 됨: " + c.getMessage().replaceAll("^\\(conn=\\d+\\) ", ""); }
                if (!s.equals(was)) System.out.printf("%5.1f초  %s%n", t, s.substring(0, Math.min(120, s.length()))); was = s; Thread.sleep(200); }
            System.out.printf("실패 %d번, %.1f초 동안%n", bad, last - first); }
    }
}
