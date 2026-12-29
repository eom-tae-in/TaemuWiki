import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.sql.*;
import java.time.LocalTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/**
 * 돌멩이 서비스의 최소 버전이에요. Java 한 프로세스와 PostgreSQL 하나로 대여를 승인하고, 결과를 조회하고, 증거를 남겨요.
 * 실행: java -cp "드라이버.jar" Pebble.java 포트 이름     (승인하는 방법은 환경 변수 MODE로 골라요)
 */
public class Pebble {
    static final String URL = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/lab");
    static final int POOL = Integer.parseInt(System.getenv().getOrDefault("POOL", "5"));
    static final BlockingQueue<Connection> pool = new LinkedBlockingQueue<>();
    static final Map<String, String> USERS = Map.of("demo-u1", "U1", "demo-u2", "U2");       // 실습용 로그인 표예요. 실제로는 12번처럼 토큰을 검증해요
    static final Map<String, Set<String>> REGIONS = Map.of("U1", Set.of("A"), "U2", Set.of("A"));
    static String name;

    static Connection connect() throws SQLException {
        var c = DriverManager.getConnection(URL, "postgres", System.getenv().getOrDefault("DB_PASSWORD", "lab"));
        try (var s = c.createStatement()) { s.execute("set search_path = pebble18; set lock_timeout = '2s'; set application_name = 'pebble18'"); }
        return c;
    }

    record Request(String id, String tenant, String user, String key, String bike) {}
    record Result(int status, String body, String note) {
        static Result held(long approval, String bike, String note) {
            return new Result(201, "{\"approval_id\":\"R" + approval + "\",\"bike_id\":\"" + bike + "\",\"state\":\"HELD\"}", note);
        }
        static Result no(int status, String error) { return new Result(status, "{\"error\":\"" + error + "\"}", ""); }
    }

    // region trace
    /** 요청 하나가 구간마다 쓴 시간이에요. 요청이 끝나면 한 줄로 남겨요 */
    static class Trace {
        final StringBuilder line = new StringBuilder(); String now = "";
        interface Work<T> { T run() throws SQLException, InterruptedException; }
        <T> T span(String step, Work<T> work) throws SQLException, InterruptedException {
            now = step; long at = System.nanoTime();
            try { return work.run(); } finally { line.append(String.format(" %s %.1fms", step, (System.nanoTime() - at) / 1e6)); }
        }
    }
    // endregion

    // region handle
    static Result handle(HttpExchange ex, Trace t, String requestId) throws Exception {
        String user = USERS.get(Objects.requireNonNullElse(ex.getRequestHeaders().getFirst("Authorization"), "").replace("Bearer ", ""));
        if (user == null) return Result.no(401, "LOGIN_REQUIRED");                                 // 누구인가
        Matcher path = Pattern.compile("/v1/tenants/(\\w+)/(rental-approvals|map)").matcher(ex.getRequestURI().getPath());
        if (!path.matches()) return Result.no(404, "NO_SUCH_PATH");
        String tenant = path.group(1);
        if (!REGIONS.get(user).contains(tenant)) return Result.no(403, "FORBIDDEN");               // 해도 되는가. DB를 보기 전에 막아요
        if (path.group(2).equals("map")) return new Result(200, MapView.read(tenant), "");
        String key = ex.getRequestHeaders().getFirst("Idempotency-Key");
        if (ex.getRequestMethod().equals("GET")) key = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "").replace("key=", "");
        if (key == null || key.isBlank()) return Result.no(400, "KEY_REQUIRED");
        Matcher body = Pattern.compile("\\{\"bike_id\":\"(\\w{1,20})\"}").matcher(new String(ex.getRequestBody().readAllBytes(), "UTF-8").strip());
        if (ex.getRequestMethod().equals("POST") && !body.matches()) return Result.no(400, "BAD_BODY");
        var q = new Request(requestId, tenant, user, key, body.matches() ? body.group(1) : null);

        // region borrow
        // 연결 빌리기. 2초까지만 기다려요
        Connection c = t.span("풀", () -> pool.poll(2, TimeUnit.SECONDS));
        if (c == null) return Result.no(503, "BUSY");
        try {
            if (q.bike == null) return Approve.find(c, q);
            return Approve.MODES.get(System.getenv().getOrDefault("MODE", "right")).approve(c, q, t);
        } catch (SQLException e) {
            // 연결이 죽었으면 새로 채워요
            try { c.rollback(); } catch (SQLException broken) { c.close(); c = connect(); }
            boolean waited = "55P03".equals(e.getSQLState());          // 줄 앞에서 2초를 넘겼어요
            if (waited) return t.now.equals("멱등") ? Result.no(409, "IN_PROGRESS") : Result.no(503, "BUSY");
            return new Result(500, "{\"error\":\"INTERNAL\"}", e.getMessage().lines().findFirst().orElse(""));
        } finally { c.setAutoCommit(true); pool.add(c); }              // 반드시 돌려줘요
        // endregion borrow
    }
    // endregion

    static void serve(HttpExchange ex) {
        long at = System.nanoTime(); var t = new Trace(); Result r;
        String id = Objects.requireNonNullElse(ex.getRequestHeaders().getFirst("X-Request-Id"), UUID.randomUUID().toString().substring(0, 8)).replaceAll("[^\\w-]", "");
        try { r = handle(ex, t, id); } catch (Exception e) { r = new Result(500, "{\"error\":\"INTERNAL\"}", e.toString()); }
        // 응답을 보내기 전에 남겨요. 응답이 가다가 사라져도 서버가 무엇을 했는지는 남아야 하니까요
        System.out.printf("%s %s %s %s |%s | 합계 %.1fms | %d %s %s%n", LocalTime.now().toString().substring(0, 12), name, id, Thread.currentThread().isVirtual() ? "가상스레드#" + Thread.currentThread().threadId() : Thread.currentThread().getName(),
                t.line, (System.nanoTime() - at) / 1e6, r.status, r.body.replaceAll("[{}\"]", ""), r.note);
        try (ex) {
            byte[] b = r.body.getBytes("UTF-8");
            ex.getResponseHeaders().set("Content-Type", "application/json"); ex.getResponseHeaders().set("X-Request-Id", id);
            if (r.body.contains("IN_PROGRESS") || r.status == 503) ex.getResponseHeaders().set("Retry-After", "1");
            ex.sendResponseHeaders(r.status, b.length); ex.getResponseBody().write(b);
        } catch (java.io.IOException gone) { System.out.println("        " + id + " 응답을 보내다 끊겼어요: " + gone.getMessage()); }
    }

    public static void main(String[] args) throws Exception {
        name = args[1];
        for (int i = 0; i < POOL; i++) pool.add(connect());
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(args[0])), 100);
        server.createContext("/", Pebble::serve);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        if (System.getenv("RELAY") != null) MapView.startRelay();
        System.out.println(name + " 준비됨. 프로세스 " + ProcessHandle.current().pid() + ", 포트 " + args[0] + ", 승인 방법 " + System.getenv().getOrDefault("MODE", "right"));
    }
}
