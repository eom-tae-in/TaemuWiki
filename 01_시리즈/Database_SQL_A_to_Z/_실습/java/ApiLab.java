import com.sun.net.httpserver.HttpServer;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.LockSupport;
import javax.sql.DataSource;

/**
 * 19장 실습: SQL은 빠른데 왜 API는 느릴까?
 *
 *   ./lab.sh java-lib                                       드라이버와 커넥션 풀을 .lib/에 내려받아요
 *   java -cp ".lib/*" java/ApiLab.java mysql connect        연결 비용
 *   java -cp ".lib/*" java/ApiLab.java pg    binding        파라미터 바인딩과 타입
 *   ... rowcount | roundtrip | batch | pool | api | api --nodelay    (끝에 --save를 붙이면 results/에 저장)
 *
 * 성능 DB(dbperf)를 읽고, 이 실습이 만든 테이블(java_lab으로 시작)에만 써요.
 */
public class ApiLab {
    static boolean mysql;
    static final StringBuilder out = new StringBuilder();

    static void print(String format, Object... args) {
        String s = args.length == 0 ? format : String.format(format, args);
        System.out.println(s);
        out.append(s).append('\n');
    }

    /** 한글을 두 칸으로 세어 표의 줄을 맞춰요. 첫 칸은 왼쪽, 나머지는 오른쪽 맞춤이에요. */
    static void row(int[] widths, String... cells) {
        StringBuilder line = new StringBuilder("  ");
        for (int i = 0; i < cells.length; i++) {
            int w = cells[i].codePoints().map(c -> c >= 0x1100 && c <= 0xFFDC && c != 0x2014 ? 2 : 1).sum();
            String gap = " ".repeat(Math.max(0, widths[i] - w));
            line.append(i == 0 ? cells[i] + gap : gap + cells[i]);
        }
        print("%s", line.toString().stripTrailing());
    }
    static String f(double ms) { return String.format(ms < 10 ? "%.2f ms" : "%.1f ms", ms); }

    static String url(int port, String options) {
        return mysql ? "jdbc:mysql://127.0.0.1:" + port + "/dbperf?connectionTimeZone=UTC" + (options.isEmpty() ? "" : "&" + options)
                     : "jdbc:postgresql://127.0.0.1:" + port + "/dbperf" + (options.isEmpty() ? "" : "?" + options);
    }
    static int directPort() { return mysql ? 13306 : 15432; }
    static Connection open(int port, String options) throws SQLException {
        return DriverManager.getConnection(url(port, options), mysql ? "root" : "postgres", "lab");
    }
    static HikariDataSource pool(int port, int size, long timeoutMs) {
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(url(port, ""));
        c.setUsername(mysql ? "root" : "postgres");
        c.setPassword("lab");
        c.setMaximumPoolSize(size);
        c.setMinimumIdle(size);
        c.setConnectionTimeout(timeoutMs);
        if (!mysql && port != directPort()) c.setConnectionInitSql("SET log_min_duration_statement = 0; SET client_min_messages = log");
        return new HikariDataSource(c);
    }
    static void exec(Connection con, String sql) throws SQLException {
        try (Statement st = con.createStatement()) { st.execute(sql); }
    }
    static double ms(long nanos) { return nanos / 1_000_000.0; }
    static double median(List<Double> v) { return percentile(v, 50); }
    static double percentile(List<Double> v, int p) {
        List<Double> s = new ArrayList<>(v);
        Collections.sort(s);
        return s.get(Math.min(s.size() - 1, (int) Math.ceil(s.size() * p / 100.0) - 1));
    }

    public static void main(String[] args) throws Exception {
        boolean noDelay = List.of(args).contains("--nodelay");
        if (noDelay) System.setProperty("sun.net.httpserver.nodelay", "true");      // 19.7절에서 켜 봐요
        mysql = args[0].equals("mysql");
        try (Connection con = open(directPort(), "")) {
            DatabaseMetaData m = con.getMetaData();
            print("%s %s · %s %s", m.getDatabaseProductName(), m.getDatabaseProductVersion().split(" ")[0],
                    m.getDriverName(), m.getDriverVersion().replaceAll(" \\(.*", ""));
        }
        switch (args[1]) {
            case "connect" -> connect();
            case "binding" -> binding();
            case "rowcount" -> rowcount();
            case "roundtrip" -> roundtrip();
            case "batch" -> batch();
            case "pool" -> poolWait();
            case "api" -> api();
            default -> throw new IllegalArgumentException(args[1]);
        }
        if (List.of(args).contains("--save"))
            Files.writeString(Path.of("results/api_" + args[1] + (noDelay ? "_nodelay" : "") + "." + args[0] + ".txt"), out);
        System.exit(0);
    }

    // ---------------------------------------------------------------- 연결 비용
    static void connect() throws Exception {
        List<Double> fresh = new ArrayList<>(), reused = new ArrayList<>();
        for (int i = 0; i < 110; i++) {
            long t = System.nanoTime();
            try (Connection con = open(directPort(), "")) { lookup(con, "R037759"); }
            if (i >= 10) fresh.add(ms(System.nanoTime() - t));
        }
        try (HikariDataSource ds = pool(directPort(), 2, 3000)) {
            for (int i = 0; i < 110; i++) {
                long t = System.nanoTime();
                try (Connection con = ds.getConnection()) { lookup(con, "R037759"); }
                if (i >= 10) reused.add(ms(System.nanoTime() - t));
            }
        }
        print("대여 한 건 조회, 100번의 중앙값 / p95");
        int[] w = {20, 12, 12};
        row(w, "매번 새로 연결", f(median(fresh)), f(percentile(fresh, 95)));
        row(w, "풀에서 빌려 쓰기", f(median(reused)), f(percentile(reused, 95)));
    }

    // #region lookup
    static Integer lookup(Connection con, String rentalId) throws SQLException {
        String sql = "SELECT fee_krw FROM rental "
                + "WHERE tenant_id = ? AND rental_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, "A");
            ps.setString(2, rentalId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;               // 없는 대여
                int fee = rs.getInt("fee_krw");
                return rs.wasNull() ? null : fee;          // NULL은 0이 아니에요
            }
        }
    }
    // #endregion

    // ---------------------------------------------------------------- 바인딩과 타입
    static void binding() throws Exception {
        try (Connection con = open(directPort(), "")) {
            exec(con, "DROP TABLE IF EXISTS java_lab_locker");
            exec(con, "CREATE TABLE java_lab_locker (log_id INTEGER PRIMARY KEY, locker_no INTEGER NOT NULL, locker_code VARCHAR(10) NOT NULL)");
            exec(con, "INSERT INTO java_lab_locker SELECT n, MOD(n, 5000), CAST(MOD(n, 5000) AS CHAR(10)) FROM "
                    + "(SELECT ROW_NUMBER() OVER (ORDER BY tenant_id, rental_id) AS n FROM rental) AS x");
            if (!mysql) exec(con, "UPDATE java_lab_locker SET locker_code = TRIM(locker_code)");
            exec(con, "CREATE INDEX java_lab_no ON java_lab_locker (locker_no)");
            exec(con, "CREATE INDEX java_lab_code ON java_lab_locker (locker_code)");
            exec(con, mysql ? "ANALYZE TABLE java_lab_locker" : "VACUUM ANALYZE java_lab_locker");
            print("java_lab_locker 100,000줄 · locker_no는 정수 열, locker_code는 글자 열");
            tryBinding(con, "locker_no = ?   setInt(7)", "locker_no", ps -> ps.setInt(1, 7));
            tryBinding(con, "locker_no = ?   setBigDecimal(7.0)", "locker_no", ps -> ps.setBigDecimal(1, new BigDecimal("7.0")));
            tryBinding(con, "locker_no = ?   setString(\"7\")", "locker_no", ps -> ps.setString(1, "7"));
            tryBinding(con, "locker_code = ? setString(\"7\")", "locker_code", ps -> ps.setString(1, "7"));
            tryBinding(con, "locker_code = ? setInt(7)", "locker_code", ps -> ps.setInt(1, 7));
            exec(con, "DROP TABLE java_lab_locker");
        }
    }
    interface Binder { void bind(PreparedStatement ps) throws SQLException; }
    static void tryBinding(Connection con, String label, String column, Binder b) throws SQLException {
        List<Double> took = new ArrayList<>();
        long found = 0;
        try (PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM java_lab_locker WHERE " + column + " = ?")) {
            for (int i = 0; i < 35; i++) {
                b.bind(ps);
                long t = System.nanoTime();
                try (ResultSet rs = ps.executeQuery()) { rs.next(); found = rs.getLong(1); }
                if (i >= 5) took.add(ms(System.nanoTime() - t));
            }
            row(new int[]{38, 8, 12}, label, found + "건", f(median(took)));
        } catch (SQLException e) {
            print("  %-38s %s", label, e.getMessage().split("\n")[0]);
        }
    }

    // ---------------------------------------------------------------- 바뀐 줄 수
    static void rowcount() throws Exception {
        for (String option : mysql ? List.of("", "useAffectedRows=true") : List.of("")) {
            try (Connection con = open(directPort(), option)) {
                exec(con, "DROP TABLE IF EXISTS java_lab_bike");
                exec(con, "CREATE TABLE java_lab_bike (bike_id VARCHAR(8) PRIMARY KEY, state VARCHAR(10) NOT NULL)");
                exec(con, "INSERT INTO java_lab_bike VALUES ('B001', 'RENTED')");
                try (Statement st = con.createStatement()) {
                    print("%s", option.isEmpty() ? "접속 옵션: 기본값" : "접속 옵션: " + option);
                    print("  이미 RENTED인 줄을 RENTED로 UPDATE   executeUpdate() = %d", st.executeUpdate("UPDATE java_lab_bike SET state = 'RENTED' WHERE bike_id = 'B001'"));
                    print("  조건에 맞는 줄이 없는 UPDATE         executeUpdate() = %d", st.executeUpdate("UPDATE java_lab_bike SET state = 'RENTED' WHERE bike_id = 'B001' AND state = 'IDLE'"));
                }
                exec(con, "DROP TABLE java_lab_bike");
            }
        }
    }

    // ---------------------------------------------------------------- 왕복 지연을 더하는 중계기
    // #region proxy
    /** DB 앞에 서서, 지나가는 데이터를 방향마다 oneWayMs만큼 늦게 전달해요. 실제 네트워크를 흉내 낸 것이에요. */
    static int slowRoad(double oneWayMs) throws Exception {
        ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofVirtual().start(() -> {
            while (true) {
                try {
                    Socket client = server.accept(), db = new Socket("127.0.0.1", directPort());
                    client.setTcpNoDelay(true);
                    db.setTcpNoDelay(true);
                    Thread.ofPlatform().daemon().start(() -> relay(client, db, oneWayMs));
                    Thread.ofPlatform().daemon().start(() -> relay(db, client, oneWayMs));
                } catch (Exception e) { return; }
            }
        });
        return server.getLocalPort();
    }
    static void relay(Socket from, Socket to, double oneWayMs) {
        try (from; to) {
            InputStream in = from.getInputStream();
            OutputStream os = to.getOutputStream();
            byte[] buf = new byte[256 * 1024];
            for (int n; (n = in.read(buf)) > 0; ) {
                LockSupport.parkNanos((long) (oneWayMs * 1_000_000));
                os.write(buf, 0, n);
            }
        } catch (Exception ignored) { }
    }
    // #endregion

    record Ride(String rentalId, String stationId, String riderId, Integer fee) { }

    static List<Ride> latestRides(Connection con, int size) throws SQLException {
        List<Ride> rides = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT rental_id, station_id, rider_id, fee_krw FROM rental WHERE tenant_id = 'A' ORDER BY rental_id DESC LIMIT ?")) {
            ps.setInt(1, size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rides.add(new Ride(rs.getString(1), rs.getString(2), rs.getString(3), (Integer) rs.getObject(4)));
            }
        }
        return rides;
    }

    // #region nplus1
    /** 대여마다 이용자의 총 대여 수를 한 번씩 물어요. 목록 1번 + 대여 수만큼 N번 */
    static Map<String, Integer> oneByOne(Connection con, List<Ride> rides)
            throws SQLException {
        Map<String, Integer> counts = new HashMap<>();
        for (Ride ride : rides) {
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM rental WHERE rider_id = ?")) {
                ps.setString(1, ride.riderId());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    counts.put(ride.riderId(), rs.getInt(1));
                }
            }
        }
        return counts;
    }

    /** 필요한 이용자를 모아 한 번에 물어요. */
    static Map<String, Integer> together(Connection con, List<Ride> rides)
            throws SQLException {
        List<String> riders = rides.stream()
                .map(Ride::riderId).distinct().toList();
        String marks = String.join(", ", Collections.nCopies(riders.size(), "?"));
        Map<String, Integer> counts = new HashMap<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT rider_id, COUNT(*) FROM rental "
                + "WHERE rider_id IN (" + marks + ") GROUP BY rider_id")) {
            for (int i = 0; i < riders.size(); i++)
                ps.setString(i + 1, riders.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) counts.put(rs.getString(1), rs.getInt(2));
            }
        }
        return counts;
    }
    // #endregion

    static void riderIndex() throws Exception {
        try (Connection con = open(directPort(), "")) {
            if (mysql) { try { exec(con, "CREATE INDEX rental_rider ON rental (rider_id)"); } catch (SQLException e) { if (e.getErrorCode() != 1061) throw e; } }
            else { exec(con, "CREATE INDEX IF NOT EXISTS rental_rider ON rental (rider_id)"); exec(con, "VACUUM ANALYZE rental"); }
        }
    }

    static void roundtrip() throws Exception {
        riderIndex();
        print("대여 100건과 이용자별 총 대여 수. 10번의 중앙값");
        int[] w = {18, 18, 18, 16};
        row(w, "더한 왕복 지연", "SELECT 1 한 번", "하나씩(101번)", "모아서(2번)");
        for (double rtt : new double[]{0, 1, 5}) {
            int port = rtt == 0 ? directPort() : slowRoad(rtt / 2);
            try (Connection con = open(port, "")) {
                List<Double> a = new ArrayList<>(), b = new ArrayList<>(), one = new ArrayList<>();
                try (PreparedStatement ps = con.prepareStatement("SELECT 1")) {
                    for (int i = 0; i < 60; i++) {
                        long t = System.nanoTime();
                        ps.executeQuery().close();
                        if (i >= 30) one.add(ms(System.nanoTime() - t));
                    }
                }
                for (int i = 0; i < 13; i++) {
                    long t = System.nanoTime();
                    Map<String, Integer> x = oneByOne(con, latestRides(con, 100));
                    long u = System.nanoTime();
                    Map<String, Integer> y = together(con, latestRides(con, 100));
                    long v = System.nanoTime();
                    if (!x.equals(y)) throw new IllegalStateException("두 방법의 답이 달라요");
                    if (i >= 3) { a.add(ms(u - t)); b.add(ms(v - u)); }
                }
                row(w, rtt == 0 ? "없음(같은 컴퓨터)" : "약 " + (int) rtt + " ms", f(median(one)), f(median(a)), f(median(b)));
            }
        }
        print("  (두 방법의 답이 같은지 매번 비교했어요)");
    }

    // ---------------------------------------------------------------- 배치
    static void batch() throws Exception {
        int port = slowRoad(0.5);
        String rewrite = mysql ? "rewriteBatchedStatements=true" : "reWriteBatchedInserts=true";
        print("1,000줄 넣기, 왕복 지연 약 1 ms 더함. 3번의 중앙값");
        measureInsert(port, "", "한 줄씩, 줄마다 커밋", false, false);
        measureInsert(port, "", "한 줄씩, 마지막에 한 번 커밋", true, false);
        measureInsert(port, "", "addBatch, 드라이버 기본값", true, true);
        measureInsert(port, rewrite, "addBatch + " + rewrite, true, true);
    }
    // #region batch
    static void insertRows(Connection con, boolean oneTransaction, boolean batch)
            throws SQLException {
        con.setAutoCommit(!oneTransaction);
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO java_lab_event (event_id, memo) VALUES (?, ?)")) {
            for (int i = 1; i <= 1000; i++) {
                ps.setInt(1, i);
                ps.setString(2, "반납 알림 " + i);
                if (batch) ps.addBatch(); else ps.executeUpdate();
            }
            if (batch) ps.executeBatch();
        }
        if (oneTransaction) con.commit();
        con.setAutoCommit(true);
    }
    // #endregion
    static void measureInsert(int port, String option, String label, boolean oneTransaction, boolean batch) throws Exception {
        List<Double> took = new ArrayList<>();
        try (Connection con = open(port, option)) {
            for (int i = 0; i < 4; i++) {
                exec(con, "DROP TABLE IF EXISTS java_lab_event");
                exec(con, "CREATE TABLE java_lab_event (event_id INTEGER PRIMARY KEY, memo VARCHAR(100) NOT NULL)");
                long t = System.nanoTime();
                insertRows(con, oneTransaction, batch);
                if (i > 0) took.add(ms(System.nanoTime() - t));
                try (Statement st = con.createStatement(); ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM java_lab_event")) {
                    rs.next();
                    if (rs.getInt(1) != 1000) throw new IllegalStateException("줄 수가 달라요");
                }
            }
            exec(con, "DROP TABLE java_lab_event");
        }
        print("  %8.0f ms  %s", median(took), label);
    }

    // ---------------------------------------------------------------- 커넥션 풀 대기
    // #region pool
    /** 요청 하나. 외부 결제 확인(50 ms)을 연결을 쥔 채로 하거나, 놓고 나서 해요. */
    static double[] request(DataSource ds, boolean holdWhileCalling)
            throws Exception {
        long start = System.nanoTime();
        long got;
        try (Connection con = ds.getConnection()) {
            got = System.nanoTime();
            lookup(con, "R037759");
            if (holdWhileCalling) Thread.sleep(50);    // 외부 호출 흉내
        }
        if (!holdWhileCalling) Thread.sleep(50);
        return new double[]{ms(got - start), ms(System.nanoTime() - start)};
    }
    // #endregion
    static void poolWait() throws Exception {
        print("풀 크기 5, 동시에 요청 40개, 요청마다 외부 호출 50 ms");
        int[] w = {16, 12, 14, 14, 14, 8};
        row(w, "외부 호출", "대기 제한", "대기 중앙값", "대기 최대", "응답 최대", "실패");
        for (long timeout : new long[]{3000, 250})
            for (boolean hold : new boolean[]{true, false}) {
                try (HikariDataSource ds = pool(directPort(), 5, timeout)) {
                    while (ds.getHikariPoolMXBean() == null || ds.getHikariPoolMXBean().getIdleConnections() < 5) {
                        try (Connection c = ds.getConnection()) { lookup(c, "R037759"); }
                        Thread.sleep(20);                  // 연결 5개가 다 만들어진 뒤에 재요
                    }
                    List<Double> wait = Collections.synchronizedList(new ArrayList<>()), total = Collections.synchronizedList(new ArrayList<>());
                    AtomicInteger failed = new AtomicInteger();
                    CountDownLatch go = new CountDownLatch(1);
                    try (ExecutorService ex = Executors.newFixedThreadPool(40)) {
                        for (int i = 0; i < 40; i++) ex.submit(() -> {
                            go.await();
                            try { double[] r = request(ds, hold); wait.add(r[0]); total.add(r[1]); }
                            catch (SQLTransientConnectionException e) { failed.incrementAndGet(); }
                            return null;
                        });
                        go.countDown();
                    }
                    row(w, hold ? "연결을 쥔 채" : "연결을 놓고", timeout + " ms", f(median(wait)), f(percentile(wait, 100)),
                            f(percentile(total, 100)), failed.get() + "건");
                }
            }
    }

    // ---------------------------------------------------------------- API 하나의 시간 쪼개기
    static class Timing {
        long poolWait, sql, fetch, json;
        int queries;
    }
    static void api() throws Exception {
        riderIndex();
        int port = slowRoad(0.5);
        try (HikariDataSource ds = pool(port, 5, 3000); Connection watcher = open(directPort(), "")) {
            List<Timing> timings = Collections.synchronizedList(new ArrayList<>());
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/rides", ex -> {
                boolean together = "mode=together".equals(ex.getRequestURI().getQuery());
                byte[] body;
                try { body = handle(ds, together, timings).getBytes(StandardCharsets.UTF_8); }
                catch (Exception e) { e.printStackTrace(); ex.sendResponseHeaders(500, -1); return; }
                ex.sendResponseHeaders(200, body.length);
                try (OutputStream os = ex.getResponseBody()) { os.write(body); }
            });
            server.start();
            HttpClient http = HttpClient.newHttpClient();
            print("GET /rides (대여 100건 + 이용자별 총 대여 수), DB까지 왕복 약 1 ms 더함. 30번의 중앙값(DB 안에서만 평균)");
            int[] w = {8, 6, 11, 11, 12, 11, 11, 11, 12};
            row(w, "방법", "쿼리", "풀 대기", "SQL 왕복", "(DB 안에서)", "줄 읽기", "JSON", "그 밖", "응답 전체");
            String first = null;
            for (String mode : List.of("one", "together")) {
                timings.clear();
                startDbClock(watcher);
                List<Double> total = new ArrayList<>();
                HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/rides?mode=" + mode)).build();
                for (int i = 0; i < 40; i++) {
                    long t = System.nanoTime();
                    String body = http.send(req, HttpResponse.BodyHandlers.ofString()).body();
                    total.add(ms(System.nanoTime() - t));
                    if (first == null) first = body;
                    if (!first.equals(body)) throw new IllegalStateException("두 방법의 응답이 달라요");
                }
                double db = readDbClock(watcher) / 40;
                List<Timing> t = timings.subList(10, 40);
                double wait = median(t.stream().map(x -> ms(x.poolWait)).toList()), sql = median(t.stream().map(x -> ms(x.sql)).toList()),
                        fetch = median(t.stream().map(x -> ms(x.fetch)).toList()), json = median(t.stream().map(x -> ms(x.json)).toList()),
                        all = median(total.subList(10, 40));
                row(w, mode.equals("one") ? "하나씩" : "모아서", "" + t.get(0).queries, f(wait), f(sql), "(" + f(db) + ")", f(fetch), f(json),
                        f(all - wait - sql - fetch - json), f(all));
            }
            server.stop(0);
        }
    }

    // DB 서버가 스스로 잰 문장 실행 시간. 앱에서 잰 시간에는 네트워크와 드라이버가 섞여 있어서 따로 물어봐요.
    static final AtomicLong pgMicros = new AtomicLong();
    static void startDbClock(Connection watcher) throws SQLException {
        if (mysql) exec(watcher, "TRUNCATE TABLE performance_schema.events_statements_summary_by_digest");
        pgMicros.set(0);
    }
    static double readDbClock(Connection watcher) throws SQLException {
        if (!mysql) return pgMicros.get() / 1000.0;
        try (Statement st = watcher.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT SUM(SUM_TIMER_WAIT) / 1e9 FROM performance_schema.events_statements_summary_by_digest "
                + "WHERE SCHEMA_NAME = 'dbperf' AND DIGEST_TEXT LIKE 'SELECT%FROM `rental`%'")) {
            rs.next();
            return rs.getDouble(1);
        }
    }
    /** PostgreSQL은 log_min_duration_statement = 0이면 문장마다 걸린 시간을 알림으로 보내 줘요. */
    static void collectPgDuration(Statement st) throws SQLException {
        for (SQLWarning w = st.getWarnings(); w != null; w = w.getNextWarning()) {
            var m = java.util.regex.Pattern.compile("duration: ([0-9.]+) ms").matcher(w.getMessage());
            if (m.find()) pgMicros.addAndGet((long) (Double.parseDouble(m.group(1)) * 1000));
        }
    }

    // #region handle
    static String handle(DataSource ds, boolean together, List<Timing> timings)
            throws Exception {
        Timing t = new Timing();
        long a = System.nanoTime();
        List<Ride> rides = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();
        try (Connection con = ds.getConnection()) {
            t.poolWait = System.nanoTime() - a;              // 연결을 기다린 시간
            query(con, t, "SELECT rental_id, station_id, rider_id, fee_krw "
                    + "FROM rental WHERE tenant_id = 'A' "
                    + "ORDER BY rental_id DESC LIMIT 100",
                    List.of(), rs -> rides.add(new Ride(
                            rs.getString(1), rs.getString(2), rs.getString(3),
                            (Integer) rs.getObject(4))));
            List<String> riders = rides.stream()
                    .map(Ride::riderId).distinct().toList();
            if (together) {
                String marks = String.join(", ",
                        Collections.nCopies(riders.size(), "?"));
                query(con, t, "SELECT rider_id, COUNT(*) FROM rental "
                        + "WHERE rider_id IN (" + marks + ") GROUP BY rider_id",
                        riders, rs -> counts.put(rs.getString(1), rs.getInt(2)));
            } else {
                for (Ride r : rides)
                    query(con, t, "SELECT rider_id, COUNT(*) FROM rental "
                            + "WHERE rider_id = ? GROUP BY rider_id",
                            List.of(r.riderId()),
                            rs -> counts.put(rs.getString(1), rs.getInt(2)));
            }
        }
        long j = System.nanoTime();
        StringBuilder json = new StringBuilder("[");
        for (Ride r : rides) {
            if (json.length() > 1) json.append(',');
            json.append("{\"rentalId\":\"").append(r.rentalId())
                .append("\",\"feeKrw\":").append(r.fee())
                .append(",\"riderRideCount\":").append(counts.get(r.riderId()))
                .append('}');
        }
        json.append(']');
        t.json = System.nanoTime() - j;                  // 글자로 바꾼 시간
        timings.add(t);
        return json.toString();
    }

    interface RowReader { void read(ResultSet rs) throws SQLException; }
    static void query(Connection con, Timing t, String sql, List<String> params,
                      RowReader reader) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            for (int i = 0; i < params.size(); i++)
                ps.setString(i + 1, params.get(i));
            long s = System.nanoTime();
            try (ResultSet rs = ps.executeQuery()) {
                long f = System.nanoTime();
                t.sql += f - s;                      // SQL을 보내고 답이 올 때까지
                while (rs.next()) reader.read(rs);
                t.fetch += System.nanoTime() - f;    // 줄을 자바 객체로 바꾼 시간
            }
            if (!mysql) collectPgDuration(ps);
        }
        t.queries++;
    }
    // #endregion
}
