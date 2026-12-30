import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 설정을 바꿔 가며 쓰는 작은 서비스. 22-06, 22-07, 22-14가 함께 써요.
 *  java Svc.java next=bike work=50 threads=10 timeout=1000
 *  켠 뒤에도 http://…:8080/set?work=500 으로 바꾸고, /stats로 센 수를 봐요(보면 0으로 돌아가요). */
class Svc {
    static final Map<String, String> conf = new ConcurrentHashMap<>();
    static int get(String k, int d) { return Integer.parseInt(conf.getOrDefault(k, "" + d)); }
    static final Map<String, LongAdder> count = new ConcurrentSkipListMap<>();
    static void add(String k) { count.computeIfAbsent(k, x -> new LongAdder()).increment(); }
    static final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(1)).build();
    static Semaphore slots;                                  // 함께 일하는 수. 톰캣의 스레드 수와 같은 역할
    static final AtomicInteger waiting = new AtomicInteger();

    /** 요청 하나. left는 부른 쪽이 앞으로 기다려 줄 ms */
    static int handle(long left, boolean alone) throws Exception {
        long until = System.currentTimeMillis() + left;      // 남은 시간을 내 시계의 시각으로 바꿔요
        if (get("show", 0) == 1) System.out.println("받은 남은 시간 " + left + "ms");
        boolean keep = get("deadline", 0) == 1;              // 1이면 남은 시간을 지켜요. need만큼은 남아야 일을 시작해요
        if (waiting.incrementAndGet() > get("queue", 1_000_000)) { waiting.decrementAndGet(); add("바로 거절"); return 503; }
        boolean in;
        try { in = !keep ? acquire() : slots.tryAcquire(Math.max(0, left - get("need", 0)), TimeUnit.MILLISECONDS); }
        finally { waiting.decrementAndGet(); }
        if (!in) { add("늦어서 안 함"); return 504; }
        try {
            if (new Random().nextInt(100) < get("fail", 0)) { add("고장"); return 500; }
            Thread.sleep(get("work", 10)); add("일함");
            int code = conf.containsKey("next") && !alone ? guard(until, keep) : 200;
            if (System.currentTimeMillis() > until) add("헛일");   // 끝냈지만 부른 쪽은 이미 떠났어요
            return code;
        } finally { slots.release(); }
    }
    static boolean acquire() throws Exception { slots.acquire(); return true; }

    /** 22-14: 다음을 부르기 전에 차단기(cut=1)와 칸막이(lane=20)를 봐요. soft=1이면 다음이 실패해도 성공으로 답해요 */
    static int guard(long until, boolean keep) throws Exception {
        boolean cut = get("cut", 0) == 1; int lane = get("lane", 0), code;
        long now = System.currentTimeMillis();
        if (cut && now < openUntil) { add("차단기가 막음"); code = 503; }
        else if (lane > 0 && calls.get() >= lane) { add("칸막이가 막음"); code = 503; }
        else {
            calls.incrementAndGet();
            try { code = next(until, keep); } finally { calls.decrementAndGet(); }
            if (cut) result(code == 200);
        }
        return get("soft", 0) == 1 ? 200 : code;
    }
    static final AtomicInteger calls = new AtomicInteger();              // 지금 다음의 답을 기다리는 수
    static volatile long openUntil; static int all, bad;
    static synchronized void result(boolean ok) {                        // 스무 번마다 세어 절반이 실패면 2초 동안 열어요
        all++; if (!ok) bad++;
        if (all >= 20) { if (bad * 2 >= all) openUntil = System.currentTimeMillis() + 2000; all = bad = 0; }
    }

    /** 다음 서비스를 불러요. retry번까지 다시 해요 */
    static int next(long until, boolean keep) throws Exception {
        int code = 0;
        for (int i = 0; i <= get("retry", 0); i++) {
            if (i > 0) {
                if (!budget()) { add("다시 안 함"); break; }
                long w = (long) get("backoff", 0) << (i - 1);
                Thread.sleep(get("jitter", 0) == 1 && w > 0 ? ThreadLocalRandom.current().nextLong(w) : w);
            }
            long mine = get("timeout", 1000), rest = until - System.currentTimeMillis();
            long t = keep ? Math.min(mine, rest) : mine;     // 내 제한과 남은 시간 중 짧은 쪽
            if (t <= 0) { add("늦어서 안 부름"); return 504; }
            add("다음을 부름");
            try {
                var q = HttpRequest.newBuilder(URI.create("http://" + conf.get("next") + ":8080/"))
                        .timeout(Duration.ofMillis(t)).header("X-Left-Ms", "" + t).build();
                code = http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode();
            } catch (HttpTimeoutException e) { code = 504; } catch (java.io.IOException e) { code = 502; }
            if (code == 200) return 200;
        }
        return code;
    }
    /** 재시도 예산: 최근 부름의 budget%까지만 다시 해요. 0이면 끝없이 */
    static final AtomicInteger coins = new AtomicInteger(1000);          // 100이 재시도 한 번 값
    static boolean budget() {
        if (get("budget", 0) == 0) return true;
        if (coins.addAndGet(-100) >= 0) return true;
        coins.addAndGet(100); return false;
    }

    public static void main(String[] a) throws Exception {
        for (String s : a) { var p = s.split("=", 2); conf.put(p[0], p[1]); }
        slots = new Semaphore(get("threads", 50), true);
        var s = HttpServer.create(new InetSocketAddress(8080), 1000);
        s.createContext("/", ex -> {
            add("받음"); if (get("budget", 0) > 0) coins.updateAndGet(c -> Math.min(1000, c + get("budget", 0)));
            String h = ex.getRequestHeaders().getFirst("X-Left-Ms");
            int code; try { code = handle(h == null ? 60_000 : Long.parseLong(h), ex.getRequestURI().getPath().equals("/list")); } catch (Exception e) { code = 500; }
            add("답 " + code); say(ex, code, code + "\n");
        });
        s.createContext("/set", ex -> {
            for (String q : ex.getRequestURI().getQuery().split("&")) { var p = q.split("=", 2); conf.put(p[0], p[1]); }
            say(ex, 200, new TreeMap<>(conf) + "\n");
        });
        s.createContext("/now", ex -> say(ex, 200, (get("threads", 50) - slots.availablePermits()) + " " + waiting.get()));   // 일하는 스레드와 줄
        s.createContext("/stats", ex -> {
            var out = new StringBuilder(); count.forEach((k, v) -> out.append(k).append(' ').append(v.sumThenReset()).append("  "));
            say(ex, 200, out + "\n");
        });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start();
        System.out.println("켜짐 " + new TreeMap<>(conf));
    }
    static void say(HttpExchange ex, int code, String text) {
        try (ex) { byte[] b = text.getBytes("UTF-8"); ex.sendResponseHeaders(code, b.length); ex.getResponseBody().write(b); }
        catch (Exception e) { add("받을 사람 없음"); }        // 부른 쪽이 연결을 이미 닫았어요
    }
}
