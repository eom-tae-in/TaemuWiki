import java.io.*;
import java.lang.management.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import mini.PgWire;

/** BatchLab이 H2와 미니 PostgreSQL 드라이버를 클래스 경로에 올려 -Xmx64m으로 띄우는 자식 프로그램. */
public class BatchChild {
    static final String PG = "jdbc:minipg://127.0.0.1:54329/postgres", PG_SLOW = "jdbc:minipg://127.0.0.1:54330/postgres";

    public static void main(String[] args) throws Exception {
        try (DelayProxy proxy = new DelayProxy(54330, 54329, 500_000)) {   // 한 방향 0.5ms씩 늦춰 먼 네트워크를 흉내
            insertWays(proxy);
            batchFailure();
            bigRead();
            fetchSweep();
            portalRule();
        }
    }

    // ── 도우미 ───────────────────────────────────────────────────────
    static Connection pg(String url) throws SQLException { Properties p = new Properties(); p.setProperty("user", "test"); return DriverManager.getConnection(url, p); }
    static Connection h2() throws SQLException { return DriverManager.getConnection("jdbc:h2:mem:batch;DB_CLOSE_DELAY=-1", "sa", ""); }
    static void exec(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement()) { st.execute(sql); } }
    static String one(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getString(1); } }
    static long trips(Connection c) throws SQLException { return c.unwrap(PgWire.class).roundTrips; }

    interface Way { void run(Connection c, int n) throws Exception; }

    static void reset(Connection c) throws SQLException { exec(c, "DROP TABLE IF EXISTS item"); exec(c, "CREATE TABLE item(id INT PRIMARY KEY, name VARCHAR(40), price NUMERIC(10,2))"); }
    static void bind(PreparedStatement ps, int base, int i) throws SQLException { ps.setInt(base + 1, i); ps.setString(base + 2, "상품-" + i); ps.setBigDecimal(base + 3, new java.math.BigDecimal(i).movePointLeft(2)); }

    static final String INS = "INSERT INTO item VALUES (?, ?, ?)";
    static final Map<String, Way> WAYS = new LinkedHashMap<>();
    static {
        WAYS.put("autoCommit=true, 한 행씩", (c, n) -> {
            try (PreparedStatement ps = c.prepareStatement(INS)) { for (int i = 0; i < n; i++) { bind(ps, 0, i); ps.executeUpdate(); } }
        });
        WAYS.put("트랜잭션 하나, 한 행씩", (c, n) -> {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(INS)) { for (int i = 0; i < n; i++) { bind(ps, 0, i); ps.executeUpdate(); } }
            c.commit(); c.setAutoCommit(true);
        });
        WAYS.put("트랜잭션 + addBatch 1000개씩", (c, n) -> {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(INS)) {
                for (int i = 0; i < n; i++) { bind(ps, 0, i); ps.addBatch(); if ((i + 1) % 1000 == 0) ps.executeBatch(); }
                ps.executeBatch();
            }
            c.commit(); c.setAutoCommit(true);
        });
        WAYS.put("다중 행 VALUES 1000행씩", (c, n) -> {
            String sql = "INSERT INTO item VALUES " + String.join(", ", Collections.nCopies(1000, "(?, ?, ?)"));
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                for (int start = 0; start < n; start += 1000) { for (int k = 0; k < 1000; k++) bind(ps, k * 3, start + k); ps.executeUpdate(); }
            }
            c.commit(); c.setAutoCommit(true);
        });
        WAYS.put("COPY FROM STDIN", (c, n) -> {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < n; i++) sb.append(i).append('\t').append("상품-").append(i).append('\t').append(new java.math.BigDecimal(i).movePointLeft(2)).append('\n');
            c.unwrap(PgWire.class).copyIn("COPY item FROM STDIN", new ByteArrayInputStream(sb.toString().getBytes(StandardCharsets.UTF_8)));
        });
    }

    // ① ------------------------------------------------------------------
    static void insertWays(DelayProxy proxy) throws Exception {
        int n = 5000;
        System.out.println("① 5,000행 넣기 — PostgreSQL 16 (같은 컴퓨터 / 한 방향 0.5ms씩 늦춘 연결)");
        try (Connection warm = pg(PG)) { for (Way w : WAYS.values()) { reset(warm); w.run(warm, 1000); } }   // 데우기
        for (Map.Entry<String, Way> e : WAYS.entrySet()) {
            StringBuilder line = new StringBuilder(String.format("  %-24s", e.getKey()));
            for (String url : List.of(PG, PG_SLOW)) {
                try (Connection c = pg(url)) {
                    reset(c);
                    long t0 = trips(c), t = System.nanoTime();
                    e.getValue().run(c, n);
                    long ms = (System.nanoTime() - t) / 1_000_000, rt = trips(c) - t0;
                    String rows = one(c, "SELECT count(*) FROM item");
                    line.append(String.format(" | %s %6d ms, 왕복 %5d번, %s행", url == PG ? "같은 컴퓨터" : "늦춘 연결", ms, rt, rows));
                }
            }
            System.out.println(line);
        }
        System.out.println("  H2(같은 JVM 안, 네트워크 없음):");
        try (Connection c = h2()) {
            for (String name : List.of("autoCommit=true, 한 행씩", "트랜잭션 하나, 한 행씩", "트랜잭션 + addBatch 1000개씩", "다중 행 VALUES 1000행씩")) {
                reset(c); WAYS.get(name).run(c, 1000);
                reset(c);
                long t = System.nanoTime();
                WAYS.get(name).run(c, n);
                System.out.printf("  %-24s | %6d ms%n", name, (System.nanoTime() - t) / 1_000_000);
            }
        }
    }

    // ② ------------------------------------------------------------------
    static void batchFailure() throws Exception {
        System.out.println("\n② 배치 중간 실패 — 5개 중 3번째가 이미 있는 키(id 1), autoCommit=true");
        for (String db : List.of("H2", "PostgreSQL")) {
            try (Connection c = db.equals("H2") ? h2() : pg(PG)) {
                reset(c);
                exec(c, "INSERT INTO item VALUES (1, '먼저 있던 상품', 1.00)");
                try (PreparedStatement ps = c.prepareStatement(INS)) {
                    for (int id : new int[] { 10, 11, 1, 12, 13 }) { bind(ps, 0, id); ps.addBatch(); }
                    try { ps.executeBatch(); System.out.println("  " + db + " 성공?"); }
                    catch (BatchUpdateException e) {
                        System.out.printf("  %-10s BatchUpdateException %s, getUpdateCounts() = %s, 남은 행 %s개(먼저 있던 1개 포함)%n",
                                db, e.getSQLState(), Arrays.toString(e.getUpdateCounts()), one(c, "SELECT count(*) FROM item"));
                    }
                }
            }
        }
    }

    // ③ ------------------------------------------------------------------
    static void bigRead() throws Exception {
        System.out.println("\n③ 100만 행 읽기 — 자식 JVM 힙 한도 " + Runtime.getRuntime().maxMemory() / (1024 * 1024) + "MB");
        try (Connection c = pg(PG)) {
            exec(c, "CREATE TABLE big AS SELECT g AS id, 'name-' || g AS name, (g * 1.5)::numeric(12,2) AS price FROM generate_series(1, 1000000) g");
            System.out.println("  표 크기(서버) " + one(c, "SELECT pg_size_pretty(pg_total_relation_size('big'))"));
        }
        read("fetchSize 0 (기본: 전부 받기)", true, 0);
        read("autoCommit=true + fetchSize 1000", true, 1000);
        read("autoCommit=false + fetchSize 1000", false, 1000);
    }

    static void read(String label, boolean autoCommit, int fetch) {
        System.gc();
        for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans()) if (mp.getType() == MemoryType.HEAP) mp.resetPeakUsage();
        long t = System.nanoTime();
        String result;
        boolean oom = false;
        Connection c = null;
        try {
            c = pg(PG);
            long t0 = trips(c);
            c.setAutoCommit(autoCommit);
            long rows = 0;
            java.math.BigDecimal sum = java.math.BigDecimal.ZERO;
            try (Statement st = c.createStatement()) {
                st.setFetchSize(fetch);
                try (ResultSet rs = st.executeQuery("SELECT id, name, price FROM big")) {
                    while (rs.next()) { rows++; sum = sum.add(rs.getBigDecimal(3)); }
                }
            }
            result = String.format("%,d행 합계 %s, 왕복 %d번", rows, sum.toPlainString(), trips(c) - t0);
            if (!c.getAutoCommit()) c.commit();
        } catch (OutOfMemoryError e) {
            result = "OutOfMemoryError: " + e.getMessage();
            oom = true;
        } catch (SQLException e) {
            result = "SQLException " + e.getSQLState() + " " + e.getMessage();
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        long peak = 0;
        for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans()) if (mp.getType() == MemoryType.HEAP) peak += mp.getPeakUsage().getUsed();
        System.out.printf("  %-34s → %s (%,d ms%s)%n", label, result, (System.nanoTime() - t) / 1_000_000, oom ? "" : ", 힙 최고 약 " + peak / (1024 * 1024) + "MB");
    }

    // ④ ------------------------------------------------------------------
    static void fetchSweep() throws Exception {
        System.out.println("\n④ fetchSize와 왕복 — 5만 행을 늦춘 연결로 읽기 (autoCommit=false)");
        for (int fetch : new int[] { 10, 100, 1000, 10000 }) {
            System.gc();
            for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans()) if (mp.getType() == MemoryType.HEAP) mp.resetPeakUsage();
            try (Connection c = pg(PG_SLOW)) {
                c.setAutoCommit(false);
                long t0 = trips(c), t = System.nanoTime(), rows = 0;
                try (Statement st = c.createStatement()) {
                    st.setFetchSize(fetch);
                    try (ResultSet rs = st.executeQuery("SELECT id, name, price FROM big WHERE id <= 50000")) { while (rs.next()) rows++; }
                }
                long ms = (System.nanoTime() - t) / 1_000_000, rt = trips(c) - t0;
                c.commit();
                long peak = 0;
                for (MemoryPoolMXBean mp : ManagementFactory.getMemoryPoolMXBeans()) if (mp.getType() == MemoryType.HEAP) peak += mp.getPeakUsage().getUsed();
                System.out.printf("  fetchSize %,6d: %,d행, 왕복 %,6d번, %,6d ms, 힙 최고 약 %dMB%n", fetch, rows, rt, ms, peak / (1024 * 1024));
            }
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void portalRule() throws Exception {
        System.out.println("\n⑤ 왜 트랜잭션 안에서만 조금씩 읽을 수 있나 — 프로토콜로 직접: 3행만 Execute → Sync → 3행 더 Execute");
        for (boolean begin : new boolean[] { false, true }) {
            try (Connection c = pg(PG)) {
                PgWire w = c.unwrap(PgWire.class);
                if (begin) w.simpleQuery("BEGIN");
                PgWire.Result first = w.openCursor("SELECT g FROM generate_series(1, 10) g", List.of(), 3);
                String firstRows = first.rows().stream().map(r -> r[0]).toList() + (w.suspended ? " (멈춤)" : "");
                String second;
                try { PgWire.Result r = w.fetchMore(3); second = r.rows().stream().map(x -> x[0]).toList() + (w.suspended ? " (멈춤)" : ""); }
                catch (SQLException e) { second = "오류 " + e.getSQLState() + " (" + e.getMessage() + ")"; }
                System.out.printf("  %-26s 첫 Execute %s → 다음 Execute %s%n", begin ? "BEGIN 안(명시적 트랜잭션)" : "autoCommit(암묵적 트랜잭션)", firstRows, second);
                if (begin) w.simpleQuery("COMMIT");
            }
        }
    }

    // ── 왕복 지연 흉내: 받은 바이트를 정해진 시간 뒤에 넘겨줘요 ─────────────────────
    static final class DelayProxy implements AutoCloseable {
        final ServerSocket server;
        final ExecutorService pool = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });

        DelayProxy(int listen, int target, long delayNanos) throws IOException {
            server = new ServerSocket(listen, 50, InetAddress.getLoopbackAddress());
            pool.submit(() -> {
                while (!server.isClosed()) {
                    Socket client = server.accept(), upstream = new Socket(InetAddress.getLoopbackAddress(), target);
                    client.setTcpNoDelay(true); upstream.setTcpNoDelay(true);
                    pipe(client, upstream, delayNanos);
                    pipe(upstream, client, delayNanos);
                }
                return null;
            });
        }

        void pipe(Socket from, Socket to, long delayNanos) {
            record Chunk(long due, byte[] data) {}
            BlockingQueue<Chunk> q = new LinkedBlockingQueue<>();
            pool.submit(() -> {
                byte[] buf = new byte[64 * 1024];
                try (InputStream in = from.getInputStream()) {
                    for (int n; (n = in.read(buf)) > 0; ) q.put(new Chunk(System.nanoTime() + delayNanos, Arrays.copyOf(buf, n)));
                } catch (IOException ignored) { }
                q.put(new Chunk(0, null));
                return null;
            });
            pool.submit(() -> {
                try (OutputStream out = to.getOutputStream()) {
                    for (Chunk c; (c = q.take()).data() != null; ) {
                        long wait = c.due() - System.nanoTime();
                        if (wait > 0) java.util.concurrent.locks.LockSupport.parkNanos(wait);
                        out.write(c.data());
                        out.flush();
                    }
                } catch (IOException ignored) { }
                try { from.close(); to.close(); } catch (IOException ignored) { }
                return null;
            });
        }

        @Override public void close() throws IOException { server.close(); pool.shutdownNow(); }
    }
}
