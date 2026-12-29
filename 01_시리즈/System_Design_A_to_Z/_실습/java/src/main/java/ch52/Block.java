package ch52;

import static lab.Lab.*;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/**
 * 브라우저 → 엣지 → 서버 → 원본. 층마다 답을 기억하는 링크 하나를 차단하고, 마지막으로 열린 때를 재요.
 * 층 사이는 진짜 HTTP이고, 브라우저와 엣지의 기억은 HTTP 캐시 규칙을 따르는 작은 코드예요. 원본은 메모리에 있어요.
 */
public class Block {
    static final long START = System.nanoTime();
    static double now() { return (System.nanoTime() - START) / 1e9; }
    static final double BLOCK_AT = 12, END_AT = 46;
    static final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();

    /** 답 하나. maxAge가 음수면 수명을 적지 않은 답이에요. */
    record Answer(int status, double maxAge, double age, boolean store) { boolean open() { return status == 301 || status == 302; } }

    /** 링크마다 다른 방법. 층마다 10초씩 기억해도 되는지가 달라요. */
    enum Way {
        FOREVER("301, 수명을 안 적음"), EACH("302, 층마다 10초"), AGE("302, 읽은 때부터 10초"), LIST("302, 차단 목록 따로");
        final String title; Way(String t) { title = t; }
    }

    // ---- 원본과 차단 목록
    static final Set<String> blocked = ConcurrentHashMap.newKeySet();
    static final Map<String, Double> expires = new ConcurrentHashMap<>();
    static final Map<String, AtomicInteger> asked = new ConcurrentHashMap<>();      // "origin/EACH" → 횟수
    static void count(String who) { asked.computeIfAbsent(who, k -> new AtomicInteger()).incrementAndGet(); }

    // #region origin
    static Answer origin(String code) {
        count("origin/" + code);
        double left = expires.getOrDefault(code, 1e9) - now();     // 만료까지 남은 초
        if (blocked.contains(code) || left <= 0) return new Answer(410, 10, 0, true);
        return switch (code) {
            case "FOREVER" -> new Answer(301, -1, 0, true);        // 수명을 적지 않음
            case "LIST" -> new Answer(302, 3_600, 0, true);        // 엣지만 길게 기억
            case "CLIP" -> new Answer(302, Math.min(10, Math.floor(left)), 0, true);
            default -> new Answer(302, 10, 0, true);
        };
    }
    // #endregion

    /** 답을 기억하는 층 하나. 브라우저, 엣지, 서버가 모두 이 코드를 써요. */
    static class Layer {
        record Kept(Answer answer, double at) {}
        final Map<String, Kept> kept = new ConcurrentHashMap<>();
        final java.util.function.Function<String, Answer> up; final double unlabeled;
        Layer(java.util.function.Function<String, Answer> up, double unlabeled) { this.up = up; this.unlabeled = unlabeled; }

        // #region fresh
        /** 기억해 둔 답을 아직 써도 되나? age는 앞의 층들이 이미 들고 있던 시간이에요 */
        boolean fresh(Kept k) {
            double here = now() - k.at;                            // 내가 들고 있은 시간
            double life = k.answer.maxAge < 0 ? unlabeled : k.answer.maxAge;
            return here + k.answer.age < life;
        }
        // #endregion
        Answer get(String code) {
            var k = kept.get(code);
            if (k == null || !fresh(k)) { k = new Kept(up.apply(code), now()); if (k.answer.store) kept.put(code, k); }
            double age = code.equals("EACH") ? 0 : k.answer.age + now() - k.at;     // EACH만 들고 있던 시간을 안 알려요
            return new Answer(k.answer.status, k.answer.maxAge, age, k.answer.store);
        }
    }

    /** 차단 목록을 따로 받는 엣지 */
    static final class Edge extends Layer {
        final Set<String> list = ConcurrentHashMap.newKeySet(); final double lease; volatile boolean cut; volatile double heard = 0;
        Edge(URI server, double lease) { super(code -> ask(server, code), 60); this.lease = lease; }

        // #region edge
        /** 5초마다. 못 받으면 heard가 그대로라 오래된 줄 알 수 있어요 */
        void pull() {
            if (cut) return;                         // 목록을 주는 곳과 끊긴 엣지
            list.addAll(blocked); heard = now();
        }
        Answer open(String code) {
            if (list.contains(code)) return new Answer(410, 0, 0, false);
            if (now() - heard > lease)               // 모르면 안 열어요
                return new Answer(503, 0, 0, false);
            var a = get(code);                       // 짝은 오래 기억해도 돼요
            return new Answer(a.status, 0, 0, false);  // 브라우저는 기억하지 마세요
        }
        // #endregion
    }

    static Answer ask(URI to, String code) {
        try {
            var r = http.send(HttpRequest.newBuilder(to.resolve("/" + code)).build(), HttpResponse.BodyHandlers.discarding());
            var h = r.headers(); var cc = h.firstValue("Cache-Control").orElse("");
            double max = cc.startsWith("max-age=") ? Double.parseDouble(cc.substring(8)) : -1;
            return new Answer(r.statusCode(), max, Double.parseDouble(h.firstValue("Age").orElse("0")), !cc.equals("no-store"));
        } catch (IOException | InterruptedException e) { throw new IllegalStateException(e); }
    }
    static URI serve(java.util.function.Function<String, Answer> answer) throws IOException {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 200); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> {
            var a = answer.apply(x.getRequestURI().getPath().substring(1)); var h = x.getResponseHeaders();
            if (a.open()) h.set("Location", "https://example.com/long");
            if (!a.store) h.set("Cache-Control", "no-store"); else if (a.maxAge >= 0) h.set("Cache-Control", "max-age=" + (long) a.maxAge);
            if (a.age > 0) h.set("Age", String.valueOf((long) Math.ceil(a.age)));          // 올림. 남은 수명을 길게 잡지 않아요
            x.sendResponseHeaders(a.status, -1); x.close();
        });
        s.start(); return URI.create("http://127.0.0.1:" + s.getAddress().getPort());
    }

    static final Map<String, Double> lastOpen = new ConcurrentHashMap<>(); static final Map<String, AtomicInteger> clicks = new ConcurrentHashMap<>();
    /** 이 링크를 1초마다 누르는 사람 한 명 */
    static Runnable person(String name, String code, URI edge, double from) {
        var browser = new Layer(c -> ask(edge, c), 1e9);                                   // 수명 없는 301은 계속 들고 있어요
        return () -> {
            try {
                for (double t = from; t < END_AT; t += 1) {
                    Thread.sleep(Math.max(0, (long) ((t - now()) * 1000)));
                    var a = browser.get(code); clicks.computeIfAbsent(name, k -> new AtomicInteger()).incrementAndGet();
                    if (a.open()) lastOpen.merge(name, now(), Math::max);
                }
            } catch (InterruptedException ignored) { }
        };
    }

    public static void main(String[] args) throws Exception {
        var server = new Layer(Block::origin, 60); var toServer = serve(server::get);
        var edges = new ArrayList<Edge>(); var doors = new ArrayList<URI>(); var beat = Executors.newScheduledThreadPool(4);
        for (int i = 0; i < 6; i++) {
            var e = new Edge(toServer, i == 5 ? 1e9 : 15); edges.add(e);                    // 마지막 하나는 "모르면 안 연다"가 없어요
            doors.add(serve(code -> { count("edge/" + code); return code.equals("LIST") ? e.open(code) : e.get(code); }));
            beat.scheduleAtFixedRate(e::pull, 0, 5_000 , TimeUnit.MILLISECONDS);
        }
        expires.put("PLAIN", BLOCK_AT); expires.put("CLIP", BLOCK_AT);
        var luck = new Random(52); var crowd = Executors.newVirtualThreadPerTaskExecutor();
        for (var w : Way.values()) for (int p = 0; p < 36; p++) {
            boolean list = w == Way.LIST; int e = p % (list ? 4 : 6);
            crowd.submit(person(w.name(), w.name(), doors.get(e), luck.nextDouble() * 11));
        }
        for (int p = 0; p < 36; p++) for (var code : List.of("PLAIN", "CLIP")) crowd.submit(person(code, code, doors.get(p % 6), luck.nextDouble() * 11));
        for (int p = 0; p < 6; p++) { crowd.submit(person("cut-lease", "LIST", doors.get(4), p * 0.15)); crowd.submit(person("cut-none", "LIST", doors.get(5), p * 0.15)); }

        Thread.sleep((long) ((BLOCK_AT - 1 - now()) * 1000)); edges.get(4).cut = edges.get(5).cut = true;       // 차단 1초 전에 끊겨요
        Thread.sleep((long) ((BLOCK_AT - now()) * 1000)); for (var w : Way.values()) blocked.add(w.name());
        crowd.shutdown(); crowd.awaitTermination(60, TimeUnit.SECONDS); beat.shutdownNow();

        say("[링크 하나를 차단했어요. 브라우저 36개가 1초마다 눌러요. 엣지 6곳, 서버 하나]");
        say("  %s%s%s%s%s", pad("방법", 24), pad("마지막으로 열린 때", 20), pad("클릭", 9), pad("엣지가 본 클릭", 16), "원본이 받은 조회");
        for (var w : Way.values()) {
            double after = lastOpen.get(w.name()) - BLOCK_AT; int edge = asked.get("edge/" + w).get();
            if (w == Way.LIST) edge -= clicks.get("cut-lease").get() + clicks.get("cut-none").get();
            say("  %s%s%s%s%d", pad(w.title, 24), pad(after > END_AT - BLOCK_AT - 2 ? "34초 뒤에도 열림" : "%.1f초 뒤".formatted(after), 20),
                pad("%,d".formatted(clicks.get(w.name()).get()), 9), pad("%,d".formatted(edge), 16), asked.get("origin/" + w).get());
        }
        say("\n[차단 1초 전에 목록과 끊긴 엣지]");
        for (var x : List.of(List.of("cut-none", "그냥 계속 엶"), List.of("cut-lease", "15초 못 받으면 멈춤"))) {
            double after = lastOpen.get(x.get(0)) - BLOCK_AT;
            say("  %s%s", pad(x.get(1), 24), after > END_AT - BLOCK_AT - 2 ? "34초 뒤에도 열림" : "%.1f초 뒤까지 열림".formatted(after));
        }
        say("\n[만료 시각이 지난 링크]");
        say("  %s%.1f초 뒤까지 열림", pad("늘 10초를 적음", 24), Math.max(0, lastOpen.get("PLAIN") - BLOCK_AT));
        say("  %s%.1f초 뒤까지 열림", pad("남은 시간까지만 적음", 24), Math.max(0, lastOpen.get("CLIP") - BLOCK_AT));
        System.exit(0);
    }
}
