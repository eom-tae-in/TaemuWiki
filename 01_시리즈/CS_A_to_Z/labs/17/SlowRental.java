import com.sun.net.httpserver.*;
import com.zaxxer.hikari.*;
import java.net.*;
import java.net.http.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/**
 * 승인은 평소 몇 ms인데 가끔 아주 느려요. 요청마다 추적 번호를 달고, 구간마다 걸린 시간을 남겨서 범인을 찾아요.
 * 가짜 결제 회사(1초)는 같은 컴퓨터의 다른 포트예요. 실제 결제는 하지 않아요.
 */
public class SlowRental {
    record Span(String trace, String name, double at, double ms) {}
    static final Queue<Span> spans = new ConcurrentLinkedQueue<>(); static final Queue<String> payLog = new ConcurrentLinkedQueue<>();
    static final long ZERO = System.nanoTime(); static double now() { return (System.nanoTime() - ZERO) / 1e6; }
    static HikariDataSource pool; static boolean fixed; static volatile int heldWhilePaying; static final HttpClient http = HttpClient.newHttpClient();

    interface Work<T> { T run() throws Exception; }
    // region span
    /** 한 구간의 시작과 길이를 추적 번호와 함께 남겨요 */
    static <T> T span(String trace, String name, Work<T> work) throws Exception {
        double at = now(); try { return work.run(); } finally { spans.add(new Span(trace, name, at, now() - at)); }
    }
    // endregion

    // region approve
    static void approve(String trace, int bike) throws Exception {
        try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) {
            c.setAutoCommit(false);
            int won = span(trace, "자전거 조건부 갱신", () -> s.executeUpdate("update slow_bike set state = 'HELD' where id = " + bike + " and state = 'AVAILABLE'"));
            if (won == 1) span(trace, "승인 기록", () -> s.executeUpdate("insert into slow_approval (bike_id) values (" + bike + ")"));
            span(trace, "커밋", () -> { c.commit(); return null; });
        }
    }
    // endregion
    // region receipt
    /** 영수증: 승인 정보를 읽고, 결제 회사에 물어보고, 결과를 적어요 */
    static void receipt(String trace) throws Exception {
        if (!fixed) {
            try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) {
                s.executeQuery("select count(*) from slow_approval where bike_id = 1");
                span(trace, "결제 회사 호출", () -> pay(trace));                              // 연결을 쥔 채 1초를 기다려요
                s.executeUpdate("insert into slow_receipt (note) values ('ok')");
            }
        } else {
            try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeQuery("select count(*) from slow_approval where bike_id = 1"); }
            span(trace, "결제 회사 호출", () -> pay(trace));                                  // 돌려주고 기다려요
            try (Connection c = span(trace, "풀에서 연결 빌리기", pool::getConnection); Statement s = c.createStatement()) { s.executeUpdate("insert into slow_receipt (note) values ('ok')"); }
        }
    }
    static int pay(String trace) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/pay")).header("traceparent", "00-" + trace + "-00f067aa0ba902b7-01").build(), HttpResponse.BodyHandlers.discarding()).statusCode();
    }
    // endregion

    static void run(String name) throws Exception {
        try (Connection c = DriverManager.getConnection(url()); Statement s = c.createStatement()) {
            s.execute("drop table if exists slow_bike, slow_approval, slow_receipt; create table slow_bike as select g as id, 'AVAILABLE' as state from generate_series(1, 5000) g; alter table slow_bike add primary key (id)");
            s.execute("create table slow_approval (id bigserial primary key, bike_id int unique); create table slow_receipt (id bigserial primary key, note text)");
        }
        spans.clear(); payLog.clear(); Random r = new Random(11); double begin = now(), end = begin + 12_000, nextA = begin, nextR = begin; int bike = 0;
        List<String> approvals = new ArrayList<>(), receipts = new ArrayList<>(); List<int[]> gauge = Collections.synchronizedList(new ArrayList<>());
        Thread meter = Thread.ofPlatform().daemon().start(() -> { while (now() < end) { var m = pool.getHikariPoolMXBean(); gauge.add(new int[] {m.getActiveConnections(), m.getThreadsAwaitingConnection()}); try { Thread.sleep(10); } catch (InterruptedException e) { return; } } });
        try (var users = Executors.newVirtualThreadPerTaskExecutor()) {
            while (Math.min(nextA, nextR) < end) {                                              // 승인 초당 60건, 영수증 초당 7건. 제멋대로 와요
                boolean a = nextA <= nextR; double due = a ? nextA : nextR; double wait = due - now(); if (wait > 0) Thread.sleep((long) wait, (int) (wait % 1 * 1_000_000));
                String trace = "%016x%016x".formatted(r.nextLong(), r.nextLong());
                if (a) { int b = ++bike; approvals.add(trace); users.submit(() -> span(trace, "POST /v1/tenants/A/rental-approvals", () -> { approve(trace, b); return null; })); nextA += -Math.log(1 - r.nextDouble()) / 60 * 1000; }
                else { receipts.add(trace); users.submit(() -> span(trace, "POST /receipts", () -> { receipt(trace); return null; })); nextR += -Math.log(1 - r.nextDouble()) / 7 * 1000; }
            }
        }
        meter.join(); Map<String, List<Span>> by = new HashMap<>(); for (Span s : spans) by.computeIfAbsent(s.trace, k -> new ArrayList<>()).add(s);
        List<Span> roots = approvals.stream().map(t -> by.get(t).stream().filter(s -> s.name.startsWith("POST")).findFirst().orElseThrow()).sorted(Comparator.comparingDouble(Span::ms)).toList();
        double mean = roots.stream().mapToDouble(Span::ms).average().orElse(0);
        System.out.printf("[%s] 승인 %d건: 평균 %.0fms, p50 %.0fms, p95 %.0fms, p99 %.0fms, 최대 %.0fms%n", name, roots.size(), mean, at(roots, .50), at(roots, .95), at(roots, .99), roots.getLast().ms);
        System.out.printf("  풀: 사용 중 평균 %.1f/10, 기다리는 요청 평균 %.1f, 최대 %d%n", gauge.stream().mapToInt(g -> g[0]).average().orElse(0), gauge.stream().mapToInt(g -> g[1]).average().orElse(0), gauge.stream().mapToInt(g -> g[1]).max().orElse(0));
        if (fixed) return;
        print("평범한 승인", by.get(roots.get(roots.size() / 2).trace)); Span slow = roots.getLast(); print("가장 느린 승인", by.get(slow.trace));
        double from = slow.at, to = slow.at + slow.ms; System.out.println("  그 승인이 기다리는 동안 연결을 쥐고 있던 요청들");
        Map<String, double[]> holders = new TreeMap<>();
        for (var e : by.entrySet()) { Span root = null, got = null; for (Span s : e.getValue()) { if (s.name.startsWith("POST")) root = s; if (s.name.startsWith("풀")) got = s; }
            double a = got.at + got.ms, z = root.at + root.ms, overlap = Math.min(z, to) - Math.max(a, from); if (overlap > 0 && !e.getKey().equals(slow.trace)) { double[] v = holders.computeIfAbsent(root.name, k -> new double[2]); v[0]++; v[1] += overlap; } }
        holders.forEach((k, v) -> System.out.printf("    %-38s %3.0f건, 쥐고 있던 시간의 합 %,6.0fms%n", k, v[0], v[1]));
        System.out.println("  결제 회사 쪽 기록(같은 추적 번호): " + payLog.peek());
    }
    static double at(List<Span> s, double p) { return s.get((int) Math.ceil(s.size() * p) - 1).ms; }
    static void print(String title, List<Span> t) {
        t.sort(Comparator.comparingDouble(Span::at)); double zero = t.getFirst().at; System.out.println("  " + title + "  trace=" + t.getFirst().trace.substring(0, 8) + "…");
        for (Span s : t) System.out.printf("    %+8.1fms  %8.1fms  %s%s%n", s.at - zero, s.ms, s.name.startsWith("POST") ? "" : "└ ", s.name);
    }
    static String url() { return System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab?user=postgres&password=lab"); }

    public static void main(String[] args) throws Exception {
        HttpServer bank = HttpServer.create(new InetSocketAddress("127.0.0.1", 18081), 100); bank.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        bank.createContext("/pay", ex -> { String t = ex.getRequestHeaders().getFirst("traceparent"); heldWhilePaying = pool.getHikariPoolMXBean().getActiveConnections(); try { Thread.sleep(1000); } catch (InterruptedException e) { } payLog.add("traceparent=" + t.substring(0, 11) + "… 처리 1,000ms"); ex.sendResponseHeaders(200, -1); ex.close(); }); bank.start();
        HikariConfig h = new HikariConfig(); h.setJdbcUrl(url()); h.setMaximumPoolSize(10); h.setConnectionTimeout(10_000); pool = new HikariDataSource(h);
        for (int i = 0; i < 300; i++) { try (Connection c = pool.getConnection()) { c.createStatement().execute("select 1"); } } pay("0".repeat(32));
        fixed = false; run("고치기 전"); fixed = true; run("고친 뒤");
        try (Connection c = pool.getConnection(); ResultSet r = c.createStatement().executeQuery("select count(*), count(distinct bike_id) from slow_approval")) { r.next(); System.out.println("[상태 확인] 승인 " + r.getInt(1) + "건, 서로 다른 자전거 " + r.getInt(2) + "대"); }
        for (boolean f : new boolean[] {false, true}) { fixed = f; regression(); }
        pool.close(); bank.stop(0); System.exit(0);
    }
    // region regression
    /** 회귀 검사: 혼자 영수증을 만들 때, 결제 회사가 일하는 동안 쥐고 있는 연결은 0개여야 해요 */
    static void regression() throws Exception {
        heldWhilePaying = -1; receipt("%032x".formatted(1));
        System.out.printf("[회귀 검사] %s: 결제 중에 쥔 연결 %d개 → %s%n", fixed ? "고친 코드" : "고치기 전 코드", heldWhilePaying, heldWhilePaying == 0 ? "통과" : "실패");
    }
    // endregion
}
