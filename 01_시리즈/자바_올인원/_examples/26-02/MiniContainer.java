import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;
import javax.tools.ToolProvider;

/**
 * 26-02 서블릿과 Jakarta EE — 톰캣 구조를 줄인 미니 컨테이너(받는 스레드 + 작업 스레드 풀 + 대기열)로
 * 서블릿 생명주기·스레드 모델·필터 체인을 재 봐요. 서블릿 API는 흉내만 낸 연습용 인터페이스예요.
 */
public class MiniContainer {

    // ---------- 연습용 "서블릿 API" ----------

    record Request(String method, String path, Map<String, String> headers, String threadName) { }

    static final class Response {
        int status = 200;
        final StringBuilder body = new StringBuilder();
        final Map<String, String> headers = new LinkedHashMap<>();
    }

    interface Servlet {
        default void init(Map<String, String> config) { }
        void service(Request req, Response res) throws Exception;
        default void destroy() { }
    }

    interface Filter { void doFilter(Request req, Response res, Chain chain) throws Exception; }
    interface Chain { void proceed(Request req, Response res) throws Exception; }

    // ---------- 컨테이너 ----------

    static final class Container implements AutoCloseable {
        final ServerSocket server;
        final ThreadPoolExecutor workers;
        final Map<String, Servlet> servlets = new LinkedHashMap<>();
        final Map<String, Boolean> initialized = new ConcurrentHashMap<>();
        final List<Filter> filters = new ArrayList<>();
        final List<String> lifecycle = Collections.synchronizedList(new ArrayList<>());
        final AtomicInteger rejected = new AtomicInteger();
        final Thread acceptor;

        Container(int maxThreads, int acceptCount) throws IOException {
            server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
            AtomicInteger n = new AtomicInteger();
            workers = new ThreadPoolExecutor(maxThreads, maxThreads, 60, TimeUnit.SECONDS, new ArrayBlockingQueue<>(acceptCount),
                    r -> new Thread(r, "exec-" + n.incrementAndGet()));
            acceptor = Thread.ofPlatform().name("acceptor").daemon().start(this::acceptLoop);
        }

        int port() { return server.getLocalPort(); }

        void acceptLoop() {
            while (!server.isClosed()) {
                try {
                    Socket s = server.accept();
                    try {
                        workers.execute(() -> handle(s));
                    } catch (RejectedExecutionException e) {          // 스레드도 대기열도 꽉 참
                        rejected.incrementAndGet();
                        write(s, 503, "busy");
                    }
                } catch (IOException e) {
                    return;
                }
            }
        }

        void handle(Socket s) {
            try (s) {
                BufferedReader in = new BufferedReader(new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
                String[] line = in.readLine().split(" ");
                Map<String, String> headers = new LinkedHashMap<>();
                for (String h; (h = in.readLine()) != null && !h.isEmpty(); ) {
                    int i = h.indexOf(':');
                    headers.put(h.substring(0, i).trim().toLowerCase(), h.substring(i + 1).trim());
                }
                Request req = new Request(line[0], line[1], headers, Thread.currentThread().getName());
                Response res = new Response();
                String key = servlets.keySet().stream().filter(req.path()::startsWith).findFirst().orElse(null);
                if (key == null) {
                    res.status = 404;
                } else {
                    Servlet sv = servlets.get(key);
                    synchronized (sv) {                               // init은 한 번만(처음 요청 때)
                        if (initialized.putIfAbsent(key, true) == null) {
                            sv.init(Map.of("greeting", "안녕"));
                            lifecycle.add("init(" + key + ") on " + req.threadName());
                        }
                    }
                    runChain(0, req, res, sv);
                }
                write(s, res.status, res.body.toString());
            } catch (Exception e) {
                try { write(s, 500, e.toString()); } catch (Exception ignored) { }
            }
        }

        void runChain(int i, Request req, Response res, Servlet sv) throws Exception {
            if (i == filters.size()) { sv.service(req, res); return; }
            filters.get(i).doFilter(req, res, (rq, rs) -> runChain(i + 1, rq, rs, sv));
        }

        static void write(Socket s, int status, String body) throws IOException {
            byte[] b = body.getBytes(StandardCharsets.UTF_8);
            OutputStream out = s.getOutputStream();
            out.write(("HTTP/1.1 " + status + " X\r\nContent-Length: " + b.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            out.write(b);
            out.flush();
        }

        @Override public void close() throws Exception {
            server.close();
            workers.shutdown();
            workers.awaitTermination(5, TimeUnit.SECONDS);
            for (var e : servlets.entrySet()) if (initialized.containsKey(e.getKey())) {
                e.getValue().destroy();
                lifecycle.add("destroy(" + e.getKey() + ")");
            }
        }
    }

    // ---------- 실험용 서블릿들 ----------

    static final class HelloServlet implements Servlet {
        String greeting;
        int unsafeCount;                                   // 모든 요청이 한 객체를 나눠 써요
        final AtomicInteger safeCount = new AtomicInteger();
        @Override public void init(Map<String, String> config) { greeting = config.get("greeting"); }
        @Override public void service(Request req, Response res) throws Exception {
            int c = unsafeCount;
            Thread.sleep(1);
            unsafeCount = c + 1;
            safeCount.incrementAndGet();
            res.body.append(greeting).append(" from ").append(req.threadName());
        }
    }

    static final class SlowServlet implements Servlet {
        @Override public void service(Request req, Response res) throws Exception {
            Thread.sleep(200);
            res.body.append("done");
        }
    }

    static final ThreadLocal<String> CURRENT_USER = new ThreadLocal<>();

    static final class WhoAmIServlet implements Servlet {
        @Override public void service(Request req, Response res) {
            String header = req.headers().get("x-user");
            if (header != null) CURRENT_USER.set(header);          // 설정만 하고 지우지 않음(버그)
            res.body.append(CURRENT_USER.get() == null ? "익명" : CURRENT_USER.get());
        }
    }

    // ---------- 실험 ----------

    public static void main(String[] args) throws Exception {
        lifecycleAndThreads();
        poolSaturation();
        threadLocalLeak();
        namespace();
    }

    static HttpClient client() {
        return HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();
    }

    static void lifecycleAndThreads() throws Exception {
        System.out.println("① 생명주기와 스레드 — 서블릿 객체 하나를 작업 스레드 4개가 함께 써요");
        HelloServlet hello = new HelloServlet();
        List<String> trail = Collections.synchronizedList(new ArrayList<>());
        try (Container c = new Container(4, 1000); HttpClient http = client()) {
            c.servlets.put("/hello", hello);
            c.filters.add((rq, rs, ch) -> { trail.add("log>"); ch.proceed(rq, rs); trail.add("<log"); });
            c.filters.add((rq, rs, ch) -> {
                if (rq.path().contains("admin")) { rs.status = 403; rs.body.append("금지"); return; }
                ch.proceed(rq, rs);
            });
            List<CompletableFuture<HttpResponse<String>>> fs = new ArrayList<>();
            for (int i = 0; i < 200; i++)
                fs.add(http.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + c.port() + "/hello")).build(),
                        HttpResponse.BodyHandlers.ofString()));
            List<String> threads = fs.stream().map(CompletableFuture::join).map(r -> r.body().replaceAll(".* from ", "")).distinct().sorted().toList();
            String blocked = http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + c.port() + "/hello/admin")).build(),
                    HttpResponse.BodyHandlers.ofString()).statusCode() + "";
            System.out.println("  요청 200개를 동시에 → 처리한 스레드 " + threads + " | 서블릿 객체 1개, init "
                    + c.lifecycle.stream().filter(s -> s.startsWith("init")).count() + "번");
            System.out.println("  같은 필드를 동기화 없이 센 값 " + hello.unsafeCount + " vs AtomicInteger " + hello.safeCount.get()
                    + " ← 요청 200개 중 " + (hello.safeCount.get() - hello.unsafeCount) + "번의 증가가 사라짐");
            System.out.println("  필터 체인: 로그 필터가 감싼 횟수 " + trail.stream().filter("log>"::equals).count() + "번, /hello/admin → " + blocked
                    + "(권한 필터가 서블릿 전에 멈춤)");
        }
        System.out.println();
    }

    static void poolSaturation() throws Exception {
        System.out.println("② 작업 스레드 4개 + 대기열 2칸에 200ms짜리 요청 12개가 한꺼번에 오면");
        try (Container c = new Container(4, 2); HttpClient http = client()) {
            c.servlets.put("/slow", new SlowServlet());
            long t0 = System.nanoTime();
            List<CompletableFuture<long[]>> fs = new ArrayList<>();
            for (int i = 0; i < 12; i++) {
                fs.add(http.sendAsync(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + c.port() + "/slow")).build(),
                        HttpResponse.BodyHandlers.ofString()).thenApply(r -> new long[] {r.statusCode(), (System.nanoTime() - t0) / 1_000_000}));
            }
            Map<Long, List<Long>> byStatus = new java.util.TreeMap<>();
            for (var f : fs) { long[] r = f.join(); byStatus.computeIfAbsent(r[0], k -> new ArrayList<>()).add(r[1]); }
            for (var e : byStatus.entrySet()) {
                List<Long> ms = e.getValue().stream().sorted().toList();
                System.out.println("  " + e.getKey() + " → " + ms.size() + "개, 걸린 시간 " + ms.getFirst() + "~" + ms.getLast() + "ms");
            }
            System.out.println("  거절(503) 횟수 " + c.rejected.get() + " | 큰 숫자로 바꾸면: 톰캣 기본은 maxThreads 200, acceptCount 100");
        }
        System.out.println();
    }

    static void threadLocalLeak() throws Exception {
        System.out.println("③ 스레드 풀 + ThreadLocal을 지우지 않으면 — 작업 스레드 1개로 차례로 요청");
        try (Container c = new Container(1, 10); HttpClient http = client()) {
            c.servlets.put("/me", new WhoAmIServlet());
            List<String> got = new ArrayList<>();
            for (String user : new String[] {"kim", null, "lee", null}) {
                HttpRequest.Builder b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + c.port() + "/me"));
                if (user != null) b.header("X-User", user);
                got.add((user == null ? "(헤더 없음)" : user) + " → " + http.send(b.build(), HttpResponse.BodyHandlers.ofString()).body());
            }
            System.out.println("  " + String.join(" | ", got) + " ← 헤더 없는 요청이 앞사람으로 보임");
        }
        System.out.println();
    }

    static void namespace() throws Exception {
        System.out.println("④ javax → jakarta — 옛 이름으로 컴파일한 앱을 새 이름의 컨테이너에 올리면(연습용 가짜 API)");
        Path w = Path.of("work");
        clean(w);
        try {
            Map<String, String> src = new LinkedHashMap<>();
            src.put("oldapi/javax/servlet/Servlet.java", "package javax.servlet; public interface Servlet { String service(String req); }");
            src.put("newapi/jakarta/servlet/Servlet.java", "package jakarta.servlet; public interface Servlet { String service(String req); }");
            src.put("app/MyApp.java", "public class MyApp implements javax.servlet.Servlet { public String service(String r) { return \"hello \" + r; } }");
            src.put("app2/MyApp.java", "public class MyApp implements jakarta.servlet.Servlet { public String service(String r) { return \"hello \" + r; } }");
            src.put("host/Host.java", """
                    public class Host { public static void main(String[] a) throws Exception {
                        Object app = Class.forName("MyApp").getDeclaredConstructor().newInstance();
                        System.out.print(((jakarta.servlet.Servlet) app).service("jakarta")); } }
                    """);
            for (var e : src.entrySet()) { Path p = w.resolve("src").resolve(e.getKey()); Files.createDirectories(p.getParent()); Files.writeString(p, e.getValue()); }
            javac(w.resolve("old"), null, w.resolve("src/oldapi/javax/servlet/Servlet.java"));
            javac(w.resolve("new"), null, w.resolve("src/newapi/jakarta/servlet/Servlet.java"));
            javac(w.resolve("app"), w.resolve("old"), w.resolve("src/app/MyApp.java"));
            javac(w.resolve("app2"), w.resolve("new"), w.resolve("src/app2/MyApp.java"));
            javac(w.resolve("host"), w.resolve("new"), w.resolve("src/host/Host.java"));
            String sep = java.io.File.pathSeparator;
            String oldApp = runJava(w.resolve("host") + sep + w.resolve("new") + sep + w.resolve("app"), "Host");
            String newApp = runJava(w.resolve("host") + sep + w.resolve("new") + sep + w.resolve("app2"), "Host");
            System.out.println("  javax로 컴파일한 앱 → " + oldApp.lines().filter(l -> l.contains("Error") || l.contains("Exception")).findFirst().orElse(oldApp));
            System.out.println("  jakarta로 다시 컴파일한 앱 → " + newApp);
        } finally {
            clean(w);
        }
    }

    static void javac(Path out, Path cp, Path src) {
        List<String> a = new ArrayList<>(List.of("-d", out.toString()));
        if (cp != null) a.addAll(List.of("-cp", cp.toString()));
        a.add(src.toString());
        if (ToolProvider.getSystemJavaCompiler().run(null, null, null, a.toArray(String[]::new)) != 0) throw new IllegalStateException("javac " + src);
    }

    static String runJava(String cp, String main) throws Exception {
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        Process p = new ProcessBuilder(javaBin, "-cp", cp, main).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines()
                .filter(l -> !l.startsWith("Picked up")).reduce((x, y) -> x + "\n" + y).orElse("").strip();
        p.waitFor();
        return out;
    }

    static void clean(Path w) throws IOException {
        if (!Files.exists(w)) return;
        try (Stream<Path> s = Files.walk(w)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
