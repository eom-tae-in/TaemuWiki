import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 답을 만드는 서버(원본). 어떤 헤더를 붙일지 주소의 물음표 뒤에 적어요. 답마다 몇 번째로 만들었는지 적어 줘요.
 *   cc=Cache-Control 값   etag=1   lm=몇 초 전에 바뀌었나   vary=헤더 이름   ms=만드는 데 걸리는 시간   status=상태 코드
 *   by=헤더 이름   그 헤더의 값을 본문에 적어요. Vary로 알려 주지 않는 나쁜 본보기예요
 *   pool=1 이면 한 번에 10개만 만들 수 있어요(데이터베이스 연결 10개)
 *   old=1 이면 내용을 먼저 읽고 ms만큼 만들어요(오래 걸리는 조회)   clear=1 이면 Clear-Site-Data를 붙여요
 *   cookie=1 이면 Set-Cookie를 붙여요   size=본문을 늘릴 글자 수
 */
class Origin {
    static final AtomicInteger made = new AtomicInteger(); static volatile String version = "v1", status = "200";
    static final List<String> log = Collections.synchronizedList(new ArrayList<>());
    static final DateTimeFormatter HTTP = DateTimeFormatter.RFC_1123_DATE_TIME.withZone(ZoneOffset.UTC);
    static final Instant born = Instant.now(); static final Semaphore pool = new Semaphore(10);

    public static void main(String[] a) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(8080), 512);
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", Origin::page);
        s.createContext("/__set", x -> { var q = query(x); version = q.getOrDefault("v", version); status = q.getOrDefault("status", status); say(x, "이제 " + version + ", " + status + "\n"); });
        s.createContext("/__log", x -> { String t = String.join("", log); if (query(x).containsKey("clear")) log.clear(); say(x, t); });
        s.start();
    }

    static void page(HttpExchange x) throws java.io.IOException {
        Map<String, String> q = query(x); Headers in = x.getRequestHeaders(), out = x.getResponseHeaders();
        String version = q.containsKey("old") ? Origin.version : null;                        // old=1 이면 내용을 먼저 읽어 두고 오래 만들어요
        if (q.containsKey("pool")) pool.acquireUninterruptibly();
        if (q.containsKey("ms")) try { Thread.sleep(Long.parseLong(q.get("ms"))); } catch (InterruptedException e) { }
        if (q.containsKey("pool")) pool.release();
        if (version == null) version = Origin.version;
        String etag = "\"" + version + "\""; Instant changed = born.minusSeconds(Long.parseLong(q.getOrDefault("lm", "0")));
        out.set("Date", HTTP.format(Instant.now())); out.set("Content-Type", q.getOrDefault("type", "text/plain") + "; charset=utf-8");
        if (q.containsKey("cc")) out.set("Cache-Control", q.get("cc"));
        if (q.containsKey("etag")) out.set("ETag", etag);
        if (q.containsKey("lm")) out.set("Last-Modified", HTTP.format(changed));
        if (q.containsKey("cookie")) out.set("Set-Cookie", "SESSION=" + UUID.randomUUID());
        if (q.containsKey("clear")) out.set("Clear-Site-Data", "\"cache\"");
        if (q.containsKey("vary")) out.set("Vary", q.get("vary"));
        int code = Integer.parseInt(q.getOrDefault("status", status));
        boolean same = q.containsKey("etag") && etag.equals(in.getFirst("If-None-Match"))
            || !in.containsKey("If-None-Match") && q.containsKey("lm") && HTTP.format(changed).equals(in.getFirst("If-Modified-Since"));
        if (code == 200 && same) { note(x, 304); x.sendResponseHeaders(304, -1); x.close(); return; }
        String who = q.containsKey("vary") ? ", " + q.get("vary") + "=" + in.getFirst(q.get("vary").split(",")[0]) : "";
        if (q.containsKey("by")) who = ", " + q.get("by") + "=" + in.getFirst(q.get("by"));
        byte[] b = (version + ", " + made.incrementAndGet() + "번째로 만든 답" + who + "\n" + "가".repeat(Integer.parseInt(q.getOrDefault("size", "0")))).getBytes(StandardCharsets.UTF_8);
        note(x, code); x.sendResponseHeaders(code, b.length); if (!x.getRequestMethod().equals("HEAD")) x.getResponseBody().write(b); x.close();
    }

    static void note(HttpExchange x, int code) {
        String m = x.getRequestHeaders().getFirst("If-None-Match"), l = x.getRequestHeaders().getFirst("If-Modified-Since");
        log.add(x.getRequestMethod() + " " + x.getRequestURI().getPath() + (m != null ? "  If-None-Match: " + m : l != null ? "  If-Modified-Since: " + l : "") + "  " + code + "\n");
    }

    static Map<String, String> query(HttpExchange x) {
        Map<String, String> m = new HashMap<>(); String q = x.getRequestURI().getRawQuery();
        if (q != null) for (String kv : q.split("&")) { String[] p = kv.split("=", 2); m.put(p[0], p.length > 1 ? URLDecoder.decode(p[1], StandardCharsets.UTF_8) : ""); }
        return m;
    }

    static void say(HttpExchange x, String t) throws java.io.IOException {
        byte[] b = t.getBytes(StandardCharsets.UTF_8); x.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        x.sendResponseHeaders(200, b.length == 0 ? -1 : b.length); x.getResponseBody().write(b); x.close();
    }
}
