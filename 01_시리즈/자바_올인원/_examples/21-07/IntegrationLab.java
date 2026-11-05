import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.Duration;
import java.util.*;
import java.util.stream.*;

/**
 * 21-07 통합 테스트와 Testcontainers — 진짜와 붙여 보기
 *   ① H2(메모리 DB)로 저장소 통합 테스트: 제약 위반, 테스트마다 트랜잭션 되돌리기
 *   ② 같은 SQL, 다른 DB: H2 / H2(PostgreSQL 모드) / 진짜 PostgreSQL 16
 *   ③ "테스트용 진짜 DB"를 띄우고 버리는 비용 (Testcontainers가 컨테이너로 하는 일을 프로세스로)
 *   ④ HTTP 스텁 서버로 외부 API의 실패 방식(500·느림·이상한 본문)까지 확인
 *   java -cp <h2.jar> -Dstdout.encoding=UTF-8 IntegrationLab.java     (리눅스 root, PostgreSQL 16 서버 바이너리와 psql 필요)
 */
public class IntegrationLab {
    static final Path PGBIN = Path.of(System.getProperty("pgbin", "/usr/lib/postgresql/16/bin"));
    static final Path PGDIR = Path.of(System.getProperty("pgdir", "/tmp/pg21lab"));          // postgres 사용자가 쓸 수 있는 곳
    static final int PGPORT = 54329;

    // ── ① 테스트 대상: JDBC 저장소 ──────────────────────────
    record Order(String id, String status, long amount) { }
    static class OrderRepository {
        final Connection c;
        OrderRepository(Connection c) { this.c = c; }
        void save(Order o) throws SQLException {
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO orders(id, status, amount) VALUES (?, ?, ?)")) {
                ps.setString(1, o.id()); ps.setString(2, o.status()); ps.setLong(3, o.amount()); ps.executeUpdate();
            }
        }
        Optional<Order> find(String id) throws SQLException {
            try (PreparedStatement ps = c.prepareStatement("SELECT id, status, amount FROM orders WHERE id = ?")) {
                ps.setString(1, id);
                try (ResultSet rs = ps.executeQuery()) { return rs.next() ? Optional.of(new Order(rs.getString(1), rs.getString(2), rs.getLong(3))) : Optional.empty(); }
            }
        }
        long count() throws SQLException { try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM orders")) { rs.next(); return rs.getLong(1); } }
    }

    static void repositoryTests() throws Exception {
        System.out.println("① H2 메모리 DB로 저장소 통합 테스트");
        long t0 = System.nanoTime();
        try (Connection c = DriverManager.getConnection("jdbc:h2:mem:shop;DB_CLOSE_DELAY=-1")) {
            try (Statement s = c.createStatement()) {
                s.execute("CREATE TABLE orders(id VARCHAR(20) PRIMARY KEY, status VARCHAR(10) NOT NULL, amount BIGINT CHECK (amount >= 0))");
            }
            System.out.printf("   DB 준비(첫 연결 + 스키마) %d ms%n", (System.nanoTime() - t0) / 1_000_000);
            c.setAutoCommit(false);                                                // 테스트마다 트랜잭션을 열고 끝나면 되돌림
            String[] names = { "저장하고_찾기", "같은_id_두번_저장", "음수_금액", "다른_테스트의_흔적이_없나" };
            for (String name : names) {
                OrderRepository repo = new OrderRepository(c);
                String result;
                try {
                    switch (name) {
                        case "저장하고_찾기" -> { repo.save(new Order("A-1", "PAID", 9_000)); result = "찾음 " + repo.find("A-1").orElseThrow(); }
                        case "같은_id_두번_저장" -> { repo.save(new Order("A-2", "PAID", 1)); repo.save(new Order("A-2", "PAID", 2)); result = "(예외가 났어야)"; }
                        case "음수_금액" -> { repo.save(new Order("A-3", "PAID", -5)); result = "(예외가 났어야)"; }
                        default -> result = "남은 행 " + repo.count();
                    }
                } catch (SQLException e) {
                    result = "SQLException SQLState=" + e.getSQLState() + " — " + e.getMessage().lines().findFirst().orElse("").replaceAll("; SQL statement.*", "");
                } finally { c.rollback(); }
                System.out.printf("   %-24s → %s%n", name, result.length() > 110 ? result.substring(0, 107) + "..." : result);
            }
        }
    }

    // ── ② 같은 SQL, 다른 DB ─────────────────────────────────
    record Probe(String title, List<String> setup, String query) { }
    static final List<Probe> PROBES = List.of(
            new Probe("문자 정렬 b,B,a,A", List.of(), "SELECT x FROM (VALUES ('b'),('B'),('a'),('A')) t(x) ORDER BY x"),
            new Probe("NULL 정렬 1,NULL,2", List.of(), "SELECT x FROM (VALUES (1),(NULL),(2)) t(x) ORDER BY x"),
            new Probe("이름의 대소문자", List.of("CREATE TABLE Orders(Id INT)"), "SELECT table_name FROM information_schema.tables WHERE lower(table_name) = 'orders'"),
            new Probe("업서트 ON CONFLICT", List.of("CREATE TABLE stock(id INT PRIMARY KEY, qty INT)", "INSERT INTO stock VALUES (1, 5)",
                    "INSERT INTO stock VALUES (1, 3) ON CONFLICT (id) DO UPDATE SET qty = stock.qty + EXCLUDED.qty"), "SELECT qty FROM stock"),
            new Probe("JSONB ->>", List.of(), "SELECT '{\"a\": 1}'::jsonb ->> 'a'"),
            new Probe("FOR UPDATE SKIP LOCKED", List.of("CREATE TABLE jobs(id INT)", "INSERT INTO jobs VALUES (1)"), "SELECT id FROM jobs FOR UPDATE SKIP LOCKED"),
            new Probe("중복 키 SQLState", List.of("CREATE TABLE u(id INT PRIMARY KEY)", "INSERT INTO u VALUES (1)"), "INSERT INTO u VALUES (1)"));

    static String h2(String url, Probe p) {
        try (Connection c = DriverManager.getConnection(url); Statement s = c.createStatement()) {
            for (String sql : p.setup()) s.execute(sql);
            if (!s.execute(p.query())) return "갱신 " + s.getUpdateCount();
            List<String> rows = new ArrayList<>();
            try (ResultSet rs = s.getResultSet()) { while (rs.next()) rows.add(String.valueOf(rs.getString(1))); }
            return String.join(",", rows);
        } catch (SQLException e) {
            return "오류 " + e.getSQLState();
        }
    }
    static String pg(Probe p) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(PGBIN.resolve("psql").toString(), "-X", "-q", "-At", "-h", PGDIR.toString(), "-p", String.valueOf(PGPORT),
                "-U", "test", "-d", "postgres", "-v", "VERBOSITY=verbose", "-P", "null=null"));
        String db = "p" + Math.abs(p.title().hashCode());
        exec(List.of(PGBIN.resolve("psql").toString(), "-X", "-q", "-h", PGDIR.toString(), "-p", String.valueOf(PGPORT), "-U", "test", "-d", "postgres", "-c", "CREATE DATABASE " + db));
        cmd.set(cmd.indexOf("postgres"), db);
        for (String s : p.setup()) cmd.addAll(List.of("-c", s));
        cmd.addAll(List.of("-c", p.query()));
        String out = exec(cmd);
        Optional<String> err = out.lines().filter(l -> l.startsWith("ERROR:")).findFirst();
        if (err.isPresent()) return "오류 " + err.get().replaceAll("ERROR:\\s+([0-9A-Z]{5}).*", "$1");
        List<String> rows = out.lines().filter(l -> !l.isBlank()).toList();
        return rows.isEmpty() ? "갱신" : String.join(",", rows);
    }

    // ── ③ 진짜 PostgreSQL 띄우고 버리기 ───────────────────
    static long[] startPostgres() throws Exception {
        deleteTree(PGDIR);
        Files.createDirectories(PGDIR);
        exec(List.of("chown", "postgres:postgres", PGDIR.toString()));
        long t0 = System.nanoTime();
        exec(List.of("runuser", "-u", "postgres", "--", PGBIN.resolve("initdb").toString(), "-D", PGDIR.resolve("data").toString(), "-U", "test", "--auth=trust",
                "--locale-provider=icu", "--icu-locale=en-US", "--locale=C.UTF-8", "-E", "UTF8"));
        long t1 = System.nanoTime();
        exec(List.of("runuser", "-u", "postgres", "--", PGBIN.resolve("pg_ctl").toString(), "-D", PGDIR.resolve("data").toString(),
                "-o", "-p " + PGPORT + " -k " + PGDIR + " -c listen_addresses=", "-l", PGDIR.resolve("log").toString(), "-w", "start"));
        long t2 = System.nanoTime();
        return new long[] { (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000 };
    }
    static long stopPostgres() throws Exception {
        long t0 = System.nanoTime();
        exec(List.of("runuser", "-u", "postgres", "--", PGBIN.resolve("pg_ctl").toString(), "-D", PGDIR.resolve("data").toString(), "-m", "fast", "-w", "stop"));
        deleteTree(PGDIR);
        return (System.nanoTime() - t0) / 1_000_000;
    }

    // ── ④ 외부 API 어댑터와 스텁 서버 ─────────────────────
    static class RateUnavailable extends Exception { RateUnavailable(String m, Throwable c) { super(m, c); } }
    static class RateClient {                                                   // 우리 어댑터: 실패는 RateUnavailable 하나로
        final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(300)).build();
        final URI base;
        RateClient(URI base) { this.base = base; }
        double usdKrw(String path) throws RateUnavailable {
            try {
                HttpResponse<String> r = http.send(HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofMillis(300)).build(), HttpResponse.BodyHandlers.ofString());
                if (r.statusCode() != 200) throw new RateUnavailable("HTTP " + r.statusCode(), null);
                return Double.parseDouble(r.body().strip());
            } catch (HttpTimeoutException e) { throw new RateUnavailable("시간 초과", e);
            } catch (NumberFormatException e) { throw new RateUnavailable("이상한 본문", e);
            } catch (IOException e) { throw new RateUnavailable("연결 실패: " + e.getClass().getSimpleName(), e);
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); throw new RateUnavailable("중단", e); }
        }
    }
    static void httpTests() throws Exception {
        System.out.println("\n④ HTTP 스텁 서버로 외부 환율 API의 실패 방식까지");
        var server = com.sun.net.httpserver.HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> reply(ex, 200, "1350.5"));
        server.createContext("/500", ex -> reply(ex, 500, "boom"));
        server.createContext("/slow", ex -> { try { Thread.sleep(1_000); } catch (InterruptedException e) { } reply(ex, 200, "1351.0"); });
        server.createContext("/weird", ex -> reply(ex, 200, "N/A"));
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
        RateClient client = new RateClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
        for (String path : List.of("/ok", "/500", "/slow", "/weird")) {
            long t = System.nanoTime();
            String r;
            try { r = "환율 " + client.usdKrw(path); } catch (RateUnavailable e) { r = "RateUnavailable(" + e.getMessage() + ")"; }
            System.out.printf("   %-7s → %-34s %4d ms%n", path, r, (System.nanoTime() - t) / 1_000_000);
        }
        server.stop(0);
        RateClient closed = new RateClient(URI.create("http://127.0.0.1:" + server.getAddress().getPort()));
        long t = System.nanoTime();
        String r;
        try { r = "환율 " + closed.usdKrw("/ok"); } catch (RateUnavailable e) { r = "RateUnavailable(" + e.getMessage() + ")"; }
        System.out.printf("   %-7s → %-34s %4d ms%n", "(서버 꺼짐)", r, (System.nanoTime() - t) / 1_000_000);
    }
    static void reply(com.sun.net.httpserver.HttpExchange ex, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length);
        ex.getResponseBody().write(b);
        ex.close();
    }

    public static void main(String[] a) throws Exception {
        repositoryTests();

        System.out.println("\n③ 테스트용 진짜 PostgreSQL 16 띄우기 (initdb → start)");
        long[] st = startPostgres();
        System.out.printf("   initdb %d ms, 서버 시작 %d ms%n", st[0], st[1]);
        try {
            System.out.println("\n② 같은 SQL, 세 DB");
            System.out.printf("   %-22s | %-24s | %-24s | %s%n", "확인", "H2 기본", "H2 MODE=PostgreSQL", "PostgreSQL 16");
            int i = 0;
            for (Probe p : PROBES) {
                i++;
                String h = h2("jdbc:h2:mem:d" + i, p);
                String hp = h2("jdbc:h2:mem:m" + i + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH", p);
                System.out.printf("   %-22s | %-24s | %-24s | %s%n", p.title(), h, hp, pg(p));
            }
        } finally {
            System.out.printf("%n   PostgreSQL 멈추고 데이터 폴더 지우기 %d ms%n", stopPostgres());
        }
        httpTests();
    }

    static String exec(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }
    static void deleteTree(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
    }
}
