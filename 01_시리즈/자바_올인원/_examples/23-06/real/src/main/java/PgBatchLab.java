import java.io.StringReader;
import java.sql.BatchUpdateException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.postgresql.PGConnection;

/** 23-06 ⑥~⑩ 진짜 pgjdbc로 배치·COPY·fetchSize: mvn -q compile exec:exec */
public class PgBatchLab {
    static final int ROWS = 5000;

    public static void main(String[] args) throws Exception {
        if (args.length > 0) { Reader.main(args); return; }
        try (PgDocker pg = PgDocker.start()) {
            sql("CREATE TABLE item (id int PRIMARY KEY, name text, price numeric(10,2))");
            insertWays();
            failure();
            tooMany();
            memory();
            roundTrips();
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void insertWays() throws Exception {
        System.out.println("⑥ " + ROWS + "행 넣기 — 한 방향 0.5ms 늦춘 연결, 트랜잭션 하나");
        try (DelayProxy proxy = new DelayProxy(54330, 500_000)) {
            way(proxy, "", "한 행씩 executeUpdate          ", PgBatchLab::oneByOne);
            way(proxy, "", "addBatch 1,000개씩             ", PgBatchLab::batch);
            way(proxy, "?reWriteBatchedInserts=true", "addBatch + reWriteBatchedInserts", PgBatchLab::batch);
            way(proxy, "", "CopyManager (COPY FROM STDIN)  ", PgBatchLab::copy);
        }
    }

    interface Way { String run(Connection c) throws Exception; }

    static void way(DelayProxy proxy, String opt, String name, Way w) throws Exception {
        StringBuilder ms = new StringBuilder();
        String note = "";
        int trips = 0;
        for (int round = 0; round < (name.startsWith("한 행씩") ? 1 : 3); round++) {
            sql("TRUNCATE item");
            try (Connection c = DriverManager.getConnection("jdbc:postgresql://localhost:" + proxy.port() + "/test" + opt, PgDocker.USER, PgDocker.PASSWORD)) {
                c.setAutoCommit(false);
                proxy.roundTrips.set(0);
                long t = System.nanoTime();
                note = w.run(c);
                c.commit();
                ms.append(round == 0 ? "" : ", ").append((System.nanoTime() - t) / 1_000_000);
                trips = proxy.roundTrips.get();
            }
        }
        System.out.printf("  %s → %s ms, 왕복 %,d번, 결과 %s%n", name, ms, trips, note);
    }

    static String oneByOne(Connection c) throws SQLException {
        try (PreparedStatement ps = insert(c)) {
            int n = 0;
            for (int i = 1; i <= ROWS; i++) { bind(ps, i); n += ps.executeUpdate(); }
            return n + "행";
        }
    }

    static String batch(Connection c) throws SQLException {
        try (PreparedStatement ps = insert(c)) {
            int[] last = {};
            for (int i = 1; i <= ROWS; i++) { bind(ps, i); ps.addBatch(); if (i % 1000 == 0) last = ps.executeBatch(); }
            return "마지막 묶음의 updateCounts " + counts(last);
        }
    }

    static String copy(Connection c) throws Exception {
        String rows = IntStream.rangeClosed(1, ROWS).mapToObj(i -> i + "\t상품" + i + "\t" + i + ".50\n").collect(Collectors.joining());
        return c.unwrap(PGConnection.class).getCopyAPI().copyIn("COPY item FROM STDIN", new StringReader(rows)) + "행";
    }

    // ⑦ ------------------------------------------------------------------
    static void failure() throws Exception {
        System.out.println("\n⑦ 배치 중간 실패 — id 1이 이미 있을 때 id 1을 또 넣는 행이 중간에 하나");
        fail("5개 중 3번째,        autoCommit=true ", "", 5, 3, true);
        fail("1,000개 중 700번째,  autoCommit=true ", "", 1000, 700, true);
        fail("1,000개 중 700번째,  autoCommit=false", "", 1000, 700, false);
        fail("5개 중 3번째, reWrite, autoCommit=true", "?reWriteBatchedInserts=true", 5, 3, true);
    }

    static void fail(String name, String opt, int size, int bad, boolean auto) throws Exception {
        sql("TRUNCATE item", "INSERT INTO item VALUES (1, '원래 있던 것', 0)");
        String result, after = "";
        try (Connection c = DriverManager.getConnection(PgDocker.URL + opt, PgDocker.USER, PgDocker.PASSWORD)) {
            c.setAutoCommit(auto);
            try (PreparedStatement ps = insert(c)) {
                for (int i = 1; i <= size; i++) { bind(ps, i == bad ? 1 : 10_000 + i); ps.addBatch(); }
                ps.executeBatch();
                result = "성공?!";
            } catch (BatchUpdateException e) {
                result = e.getSQLState() + ", updateCounts " + counts(e.getUpdateCounts());
            }
            if (!auto) try { c.commit(); after = ", 이어서 commit() → 예외 없이 끝남"; } catch (SQLException e) { after = ", 이어서 commit() → " + e.getSQLState() + " " + e.getMessage(); }
        }
        System.out.println("  " + name + " → " + result + after + ", 새로 남은 행 " + (Integer.parseInt(one("SELECT count(*) FROM item")) - 1));
    }

    // ⑧ ------------------------------------------------------------------
    static void tooMany() throws Exception {
        System.out.println("\n⑧ 다중 행 INSERT 한 문장의 매개변수 한도 (행마다 3개)");
        for (int rows : new int[] {21_845, 21_846}) {
            sql("TRUNCATE item");
            String q = "INSERT INTO item VALUES " + String.join(",", java.util.Collections.nCopies(rows, "(?,?,?)"));
            try (Connection c = PgDocker.connect(); PreparedStatement ps = c.prepareStatement(q)) {
                for (int i = 0; i < rows; i++) { ps.setInt(3 * i + 1, i); ps.setString(3 * i + 2, "x"); ps.setBigDecimal(3 * i + 3, java.math.BigDecimal.ONE); }
                System.out.printf("  %,d행(매개변수 %,d개) → %,d행 성공%n", rows, rows * 3, ps.executeUpdate());
            } catch (SQLException e) { System.out.printf("  %,d행(매개변수 %,d개) → %s: %s%n", rows, rows * 3, e.getSQLState(), e.getMessage()); }
        }
    }

    // ⑨ ------------------------------------------------------------------
    static void memory() throws Exception {
        sql("CREATE TABLE big AS SELECT g AS id, '상품 이름 ' || g AS name, (g * 1.5)::numeric(12,2) AS price FROM generate_series(1, 1000000) g");
        System.out.println("\n⑨ 100만 행 읽기 — 자식 JVM 힙 한도 64MB");
        for (String[] a : new String[][] {{"true", "0", "forward", ""}, {"true", "1000", "forward", ""}, {"false", "1000", "scroll", ""}, {"false", "1000", "forward", ""}, {"true", "0", "forward", "?maxResultBuffer=10M"}}) {
            Process p = new ProcessBuilder(System.getProperty("java.home") + "/bin/java", "-Xmx64m", "-XX:+UseSerialGC", "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", System.getProperty("java.class.path"), "PgBatchLab", a[0], a[1], a[2], a[3])
                    .redirectErrorStream(true).start();
            String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
            p.waitFor();
            System.out.printf("  autoCommit=%-5s fetchSize %4s %s%s → %s%n", a[0], a[1], a[2].equals("scroll") ? "스크롤 가능" : "앞으로만  ", a[3], out.lines().filter(l -> !l.startsWith("Picked")).findFirst().orElse("?"));
        }
    }

    static class Reader {
        public static void main(String[] a) throws Exception {
            try (Connection c = DriverManager.getConnection(PgDocker.URL + a[3], PgDocker.USER, PgDocker.PASSWORD)) {
                c.setAutoCommit(Boolean.parseBoolean(a[0]));
                try (Statement st = c.createStatement(a[2].equals("scroll") ? ResultSet.TYPE_SCROLL_INSENSITIVE : ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY)) {
                    st.setFetchSize(Integer.parseInt(a[1]));
                    long n = 0;
                    try (ResultSet rs = st.executeQuery("SELECT id, name, price FROM big")) {
                        while (rs.next()) { rs.getInt(1); rs.getString(2); rs.getBigDecimal(3); n++; }
                    }
                    System.out.printf("%,d행을 끝까지 읽음%n", n);
                }
            } catch (SQLException | OutOfMemoryError e) { System.out.println(e.getClass().getSimpleName() + ": " + e.getMessage()); }
        }
    }

    // ⑩ ------------------------------------------------------------------
    static void roundTrips() throws Exception {
        System.out.println("\n⑩ 5만 행을 늦춘 연결로 읽기 (autoCommit=false)");
        try (DelayProxy proxy = new DelayProxy(54330, 500_000)) {
            for (String[] v : new String[][] {{"100"}, {"1000"}, {"10000"}}) {
                try (Connection c = DriverManager.getConnection("jdbc:postgresql://localhost:" + proxy.port() + "/test", PgDocker.USER, PgDocker.PASSWORD)) {
                    c.setAutoCommit(false);
                    try (Statement st = c.createStatement()) {
                        st.setFetchSize(Integer.parseInt(v[0]));
                        proxy.roundTrips.set(0);
                        long t = System.nanoTime();
                        int n = 0;
                        try (ResultSet rs = st.executeQuery("SELECT id, name, price FROM big WHERE id <= 50000")) { while (rs.next()) n++; }
                        System.out.printf("  fetchSize %6s → %,d행, 왕복 %d번, %d ms%n", v[0], n, proxy.roundTrips.get(), (System.nanoTime() - t) / 1_000_000);
                    }
                }
            }
        }
    }

    static PreparedStatement insert(Connection c) throws SQLException { return c.prepareStatement("INSERT INTO item (id, name, price) VALUES (?, ?, ?)"); }

    static void bind(PreparedStatement ps, int id) throws SQLException {
        ps.setInt(1, id);
        ps.setString(2, "상품" + id);
        ps.setBigDecimal(3, java.math.BigDecimal.valueOf(id));
    }

    /** [1, 1, 1, -3, -3] → "1×3, -3×2" */
    static String counts(int[] a) {
        StringBuilder sb = new StringBuilder("(길이 " + a.length + ") ");
        for (int i = 0, j; i < a.length; i = j) {
            for (j = i; j < a.length && a[j] == a[i]; j++) { }
            sb.append(i == 0 ? "" : ", ").append(a[i]).append("×").append(j - i);
        }
        return sb.toString();
    }

    static String one(String q) throws SQLException { try (Connection c = PgDocker.connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery(q)) { rs.next(); return rs.getString(1); } }
    static void sql(String... all) throws SQLException { try (Connection c = PgDocker.connect(); Statement st = c.createStatement()) { for (String s : all) st.execute(s); } }
}
