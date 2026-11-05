import com.sun.management.HotSpotDiagnosticMXBean;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.Security;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.management.ObjectName;
import javax.tools.ToolProvider;

/**
 * 28-01 프로덕션 자바 체크리스트 실습.
 * 실행: java -Dstdout.encoding=UTF-8 ProdLab.java   (약 40초, 작업 폴더 work/는 끝나면 지워요)
 * 자식 JVM은 모두 이 파일을 컴파일한 클래스로 띄워요. 신호는 자기가 띄운 자식에게만 보내요.
 */
public class ProdLab {
    static final Path WORK = Path.of("work");
    static final Path CLASSES = WORK.resolve("classes");
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    static final String JFR = Path.of(System.getProperty("java.home"), "bin", "jfr").toString();
    static final InetAddress LO = InetAddress.getLoopbackAddress();

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("child")) { child(args); return; }
        deleteWork();
        Files.createDirectories(CLASSES);
        int rc = ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", CLASSES.toString(), "ProdLab.java");
        if (rc != 0) throw new IllegalStateException("javac 실패 " + rc);
        try {
            audit();
            timeouts();
            oom();
            shutdown();
            observe();
        } finally {
            deleteWork();
        }
    }

    // ───────────────────────── ① 시작할 때 스스로 점검하기 ─────────────────────────
    static void audit() throws Exception {
        System.out.println("① 시작 점검(자식 JVM이 자기 설정을 MXBean으로 읽어 보고)");
        List<String> prod = List.of("-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError",
                "-XX:+HeapDumpOnOutOfMemoryError", "-XX:HeapDumpPath=work/",
                "-Xlog:gc*:file=work/gc.log:time,uptime,level,tags:filecount=5,filesize=20m",
                "-XX:StartFlightRecording:maxage=1h,maxsize=200m,filename=work/,dumponexit=true",
                "-Duser.timezone=UTC");
        for (List<String> jvm : List.of(List.<String>of(), prod)) {
            Run r = run(jvm, "audit");
            System.out.println(jvm.isEmpty() ? "  ▶ 옵션 없이" : "  ▶ 운영 옵션 7개(" + String.join(" ", jvm.subList(0, 3)) + " …)");
            r.out.stream().filter(l -> l.startsWith("  ")).forEach(System.out::println);
            System.out.println("    (시작~종료 " + r.ms + " ms)");
        }
    }

    static void childAudit() throws Exception {
        var hs = ManagementFactory.getPlatformMXBean(HotSpotDiagnosticMXBean.class);
        long maxMb = Runtime.getRuntime().maxMemory() >> 20;
        long ramMb = ((com.sun.management.OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean()).getTotalMemorySize() >> 20;
        String gcs = ManagementFactory.getGarbageCollectorMXBeans().stream().map(GarbageCollectorMXBean::getName).collect(Collectors.joining(", "));
        ObjectName dc = new ObjectName("com.sun.management:type=DiagnosticCommand");
        String logs = (String) ManagementFactory.getPlatformMBeanServer().invoke(dc, "vmLog",
                new Object[]{new String[]{"list"}}, new String[]{String[].class.getName()});
        String gcFile = logs.lines().filter(l -> l.contains("file=") && l.contains("gc")).map(String::strip).findFirst().orElse("없음");
        int jfr = jdk.jfr.FlightRecorder.isInitialized() ? jdk.jfr.FlightRecorder.getFlightRecorder().getRecordings().size() : 0;
        String dns = Security.getProperty("networkaddress.cache.ttl");
        p("  %-4s 최대 힙        %,d MB (RAM %,d MB의 %d%%), GC: %s", maxMb * 100 / ramMb >= 50 ? "OK" : "WARN", maxMb, ramMb, Math.round(maxMb * 100.0 / ramMb), gcs);
        p("  %-4s OOM이면 종료   ExitOnOutOfMemoryError=%s", flag(hs, "ExitOnOutOfMemoryError"), hs.getVMOption("ExitOnOutOfMemoryError").getValue());
        p("  %-4s OOM 힙 덤프    HeapDumpOnOutOfMemoryError=%s, HeapDumpPath=%s", flag(hs, "HeapDumpOnOutOfMemoryError"),
                hs.getVMOption("HeapDumpOnOutOfMemoryError").getValue(), blank(hs.getVMOption("HeapDumpPath").getValue()));
        p("  %-4s GC 로그 파일   %s", gcFile.equals("없음") ? "WARN" : "OK", gcFile.length() > 70 ? gcFile.substring(0, 70) + "…" : gcFile);
        p("  %-4s JFR 상시 녹화  녹화 %d개", jfr > 0 ? "OK" : "WARN", jfr);
        p("  %-4s 시간대         %s", TimeZone.getDefault().getID().equals("UTC") ? "OK" : "INFO", TimeZone.getDefault().getID());
        p("  INFO 기본 문자셋     %s · DNS 캐시 networkaddress.cache.ttl=%s", java.nio.charset.Charset.defaultCharset(), blank(dns));
    }

    static String flag(HotSpotDiagnosticMXBean hs, String name) { return hs.getVMOption(name).getValue().equals("true") ? "OK" : "WARN"; }

    static String blank(String s) { return s == null || s.isEmpty() ? "(없음)" : s; }

    // ───────────────────────── ② 타임아웃 — 느린 의존 서비스 하나가 전체를 멈출 때 ─────────────────────────
    static void timeouts() throws Exception {
        System.out.println("② 응답하지 않는 의존 서비스(accept만 하고 한 바이트도 안 보냄) 뒤의 우리 서비스(스레드 4개 풀)");
        try (HttpClient probe = HttpClient.newHttpClient()) {
            HttpRequest r = HttpRequest.newBuilder(URI.create("http://127.0.0.1/")).build();
            var u = URI.create("http://127.0.0.1/").toURL().openConnection();
            p("  기본값: HttpClient connectTimeout=%s · HttpRequest timeout=%s · URLConnection connect=%d read=%d (0 = 무한)",
                    probe.connectTimeout(), r.timeout(), u.getConnectTimeout(), u.getReadTimeout());
        }
        p("  리눅스가 응답 없는 SYN을 다시 보내는 횟수 tcp_syn_retries=%s", Files.readString(Path.of("/proc/sys/net/ipv4/tcp_syn_retries")).strip());
        for (Duration depTimeout : new Duration[]{null, Duration.ofMillis(300)}) {
            List<Socket> held = new CopyOnWriteArrayList<>();
            ServerSocket dep = new ServerSocket(0, 100, LO);
            Thread acceptor = Thread.ofPlatform().daemon().start(() -> {
                try { while (true) held.add(dep.accept()); } catch (IOException e) { /* 닫힘 */ }
            });
            URI depUri = URI.create("http://127.0.0.1:" + dep.getLocalPort() + "/stock");
            HttpClient toDep = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
            ExecutorService pool = Executors.newFixedThreadPool(4);
            HttpServer svc = HttpServer.create(new InetSocketAddress(LO, 0), 100);
            svc.setExecutor(pool);
            svc.createContext("/health", ex -> reply(ex, 200, "ok"));
            svc.createContext("/order", ex -> {
                HttpRequest.Builder b = HttpRequest.newBuilder(depUri);
                if (depTimeout != null) b.timeout(depTimeout);
                try {
                    toDep.send(b.build(), HttpResponse.BodyHandlers.ofString());
                    reply(ex, 200, "ordered");
                } catch (HttpTimeoutException e) {
                    reply(ex, 503, "fallback");
                } catch (Exception e) {
                    reply(ex, 500, e.getClass().getSimpleName());
                }
            });
            svc.start();
            String base = "http://127.0.0.1:" + svc.getAddress().getPort();
            try (HttpClient user = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build()) {
                long t0 = System.nanoTime();
                List<CompletableFuture<String>> orders = new ArrayList<>();
                for (int i = 0; i < 12; i++) {
                    HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/order")).timeout(Duration.ofMillis(1500)).build();
                    orders.add(user.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                            .thenApply(res -> String.valueOf(res.statusCode()))
                            .exceptionally(e -> (e.getCause() != null ? e.getCause() : e).getClass().getSimpleName()));
                }
                Thread.sleep(200);
                long th = System.nanoTime();
                String health;
                try {
                    HttpResponse<String> h = user.send(HttpRequest.newBuilder(URI.create(base + "/health")).timeout(Duration.ofMillis(1000)).build(),
                            HttpResponse.BodyHandlers.ofString());
                    health = h.statusCode() + " " + h.body() + " (" + ms(th) + " ms)";
                } catch (HttpTimeoutException e) {
                    health = "HttpTimeoutException (" + ms(th) + " ms)";
                }
                Map<String, Long> res = new TreeMap<>(orders.stream().map(CompletableFuture::join)
                        .collect(Collectors.groupingBy(s -> s, Collectors.counting())));
                long allMs = ms(t0);
                p("  ▶ 의존 서비스 호출 timeout %s", depTimeout == null ? "없음(기본값)" : depTimeout.toMillis() + " ms + 실패 시 503 대체 응답");
                p("     주문 12건 결과 %s · 12건 모두 끝난 시각 %,d ms · 그동안 /health → %s", res, allMs, health);
                p("     의존 서비스에 열린 연결 %d개", held.size());
            } finally {
                svc.stop(0);
                dep.close();
                for (Socket s : held) s.close();   // 막혀 있던 send()를 풀어 줘요
                pool.shutdownNow();
                pool.awaitTermination(3, TimeUnit.SECONDS);
                toDep.close();
                acceptor.join(1000);
            }
        }
        // 연결 단계 타임아웃: accept 대기열이 꽉 찬 서버
        try (ServerSocket full = new ServerSocket(0, 1, LO)) {
            List<Socket> fill = new ArrayList<>();
            String res = "끝까지 다 붙음";
            for (int i = 1; i <= 6; i++) {
                Socket s = new Socket();
                long t = System.nanoTime();
                try {
                    s.connect(full.getLocalSocketAddress(), 300);
                    fill.add(s);
                } catch (IOException e) {
                    res = i + "번째 connect(300 ms 제한) → " + e.getClass().getSimpleName() + ": " + e.getMessage() + " (" + ms(t) + " ms)";
                    s.close();
                    break;
                }
            }
            p("  accept를 안 하는 서버(backlog=1): 앞의 %d개 연결은 붙고, %s", fill.size(), res);
            for (Socket s : fill) s.close();
        }
    }

    // ───────────────────────── ③ OOM — 죽지 않은 좀비 서비스 ─────────────────────────
    static void oom() throws Exception {
        System.out.println("③ 백그라운드 스레드 하나가 OOM을 낸 서비스(-Xmx32m), 0.6초 뒤 /health를 물어보면");
        List<List<String>> cases = List.of(
                List.of("-Xmx32m"),
                List.of("-Xmx32m", "-XX:+ExitOnOutOfMemoryError"),
                List.of("-Xmx32m", "-XX:+HeapDumpOnOutOfMemoryError", "-XX:HeapDumpPath=work/oom.hprof", "-XX:+ExitOnOutOfMemoryError"));
        for (List<String> jvm : cases) {
            Svc s = Svc.start(jvm, "none");
            try (HttpClient c = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build()) {
                get(c, s.base + "/leak", 1000);
                Thread.sleep(600);
                String health = get(c, s.base + "/health", 1000);
                boolean alive = s.p.isAlive();
                String code = alive ? "아직 실행 중" : "종료 코드 " + s.p.exitValue();
                List<String> lines = s.drain(200);
                String oomLine = lines.stream().filter(l -> l.contains("OutOfMemoryError") || l.startsWith("Heap dump file")).map(l -> l.length() > 75 ? l.substring(0, 75) + "…" : l)
                        .collect(Collectors.joining(" | "));
                Path dump = WORK.resolve("oom.hprof");
                String dumpInfo = Files.exists(dump) ? String.format(" · 덤프 %,d KB", Files.size(dump) >> 10) : "";
                p("  ▶ %s", String.join(" ", jvm));
                p("     /health → %s · 프로세스: %s%s", health, code, dumpInfo);
                p("     로그: %s", oomLine);
                Files.deleteIfExists(dump);
            } finally {
                s.kill();
            }
        }
    }

    // ───────────────────────── ④ 우아한 종료 — SIGTERM을 받았을 때 하던 요청은? ─────────────────────────
    static void shutdown() throws Exception {
        System.out.println("④ 0.6초 걸리는 요청을 처리하는 중(0.15초 시점)에 SIGTERM을 보내면");
        record Case(String title, String hook, long killAfterMs) {}
        List<Case> cases = List.of(
                new Case("셧다운 훅 없음", "none", -1),
                new Case("훅에서 server.stop(5)로 처리 중인 요청 기다리기", "stop", -1),
                new Case("같은 훅인데 유예 0.2초 뒤 SIGKILL(유예 시간 부족)", "stop", 200));
        for (Case k : cases) {
            Svc s = Svc.start(List.of(), k.hook);
            try {
                CompletableFuture<String> slow = CompletableFuture.supplyAsync(() -> rawGet(s.port, "/slow"));
                Thread.sleep(150);
                long t = System.nanoTime();
                signal(s.p, "TERM");                              // kill -TERM (Process.destroy()는 출력 스트림까지 닫아서 안 써요)
                Thread.sleep(50);
                String fresh = rawGet(s.port, "/health");        // 종료가 시작된 뒤 새로 온 요청
                if (k.killAfterMs > 0) { Thread.sleep(k.killAfterMs - 50); signal(s.p, "KILL"); }
                String slowRes = slow.get(5, TimeUnit.SECONDS);
                boolean ended = s.p.waitFor(5, TimeUnit.SECONDS);
                long exitMs = ms(t);
                List<String> hookLog = s.drain(100).stream().filter(l -> l.startsWith("hook")).toList();
                p("  ▶ %s", k.title);
                p("     처리 중이던 /slow → %s · 종료 뒤 새 요청 → %s", slowRes, fresh);
                p("     종료 코드 %s · SIGTERM 후 %,d ms에 끝남 · 훅 로그 %s", ended ? s.p.exitValue() : "?", exitMs, hookLog);
            } finally {
                s.kill();
            }
        }
    }

    // ───────────────────────── ⑤ 관측 — 로그·녹화·덤프·메모리 ─────────────────────────
    static void observe() throws Exception {
        System.out.println("⑤ 관측 도구를 켜 두면 드는 비용과 남는 것");
        // GC 로그 회전
        Run g = run(List.of("-Xmx64m", "-Xlog:gc*:file=work/gc.log:time,uptime,level,tags:filecount=3,filesize=8k"), "work", "8");
        List<String> files;
        try (Stream<Path> st = Files.list(WORK)) {
            files = st.filter(f -> f.getFileName().toString().startsWith("gc.log")).sorted()
                    .map(f -> f.getFileName() + " " + size(f)).toList();
        }
        String first = Files.readAllLines(WORK.resolve("gc.log")).stream().filter(l -> l.contains("Pause")).findFirst().orElse("?");
        p("  GC 로그 회전(filecount=3, filesize=8k): %s", files);
        p("    한 줄 예: %s", first.length() > 110 ? first.substring(0, 110) + "…" : first);
        // JFR 상시 녹화 비용
        Map<String, List<String>> jfrCases = new java.util.LinkedHashMap<>();
        jfrCases.put("JFR 없음", List.of());
        jfrCases.put("JFR default", List.of("-XX:StartFlightRecording:filename=work/d.jfr,settings=default"));
        jfrCases.put("JFR profile", List.of("-XX:StartFlightRecording:filename=work/p.jfr,settings=profile"));
        for (var e : jfrCases.entrySet()) {
            List<Long> work = new ArrayList<>(), wall = new ArrayList<>();
            for (int i = 0; i < 3; i++) {
                Run r = run(e.getValue(), "work", "40");
                work.add(Long.parseLong(r.out.stream().filter(l -> l.startsWith("work ")).findFirst().orElseThrow().split(" ")[1]));
                wall.add(r.ms);
            }
            String extra = "";
            if (!e.getValue().isEmpty()) {
                Path f = WORK.resolve(e.getKey().endsWith("default") ? "d.jfr" : "p.jfr");
                extra = " · 파일 " + size(f) + " · 많은 이벤트 " + topEvents(f);
            }
            p("  %-12s 일 %s ms · 시작~종료 %s ms%s", e.getKey(), range(work), range(wall), extra);
        }
        // SIGQUIT 스레드 덤프
        Svc s = Svc.start(List.of(), "none");
        try {
            s.drain(100);
            signal(s.p, "QUIT");
            List<String> dump = s.drain(700);
            long threads = dump.stream().filter(l -> l.startsWith("\"")).count();
            boolean header = dump.stream().anyMatch(l -> l.startsWith("Full thread dump"));
            String dispatcher = dump.stream().filter(l -> l.startsWith("\"HTTP-Dispatcher\"")).findFirst().map(l -> l.split(" ")[0]).orElse("?");
            p("  kill -QUIT: 'Full thread dump' %s · 스레드 %d개 (%s 포함) · 덤프 뒤 프로세스 살아 있음=%s · 줄 수 %d",
                    header ? "있음" : "없음", threads, dispatcher, s.p.isAlive(), dump.size());
        } finally {
            s.kill();
        }
        // 힙을 미리 잡기 vs 미리 만지기: RSS
        for (List<String> jvm : List.of(List.<String>of(), List.of("-Xms512m", "-Xmx512m"), List.of("-Xms512m", "-Xmx512m", "-XX:+AlwaysPreTouch"))) {
            long t = System.nanoTime();
            Svc x = Svc.start(jvm, "none");
            long ready = ms(t);
            try {
                Thread.sleep(200);
                String rss = Files.readAllLines(Path.of("/proc/" + x.p.pid() + "/status")).stream()
                        .filter(l -> l.startsWith("VmRSS")).findFirst().orElse("?").replaceAll("\\s+", " ");
                p("  %-40s 준비까지 %,4d ms · %s", jvm.isEmpty() ? "옵션 없음" : String.join(" ", jvm), ready, rss);
            } finally {
                x.kill();
            }
        }
    }

    static String topEvents(Path jfr) throws Exception {
        ProcessBuilder b = new ProcessBuilder(JFR, "summary", jfr.toString()).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = b.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        record Ev(String name, long count) {}
        List<Ev> evs = new ArrayList<>();
        for (String l : out) {
            String[] f = l.trim().split("\\s+");
            if (f.length == 3 && f[0].startsWith("jdk.") && f[1].matches("\\d+")) evs.add(new Ev(f[0].substring(4), Long.parseLong(f[1])));
        }
        long total = evs.stream().mapToLong(Ev::count).sum();
        return evs.stream().sorted(Comparator.comparingLong(Ev::count).reversed()).limit(3)
                .map(e -> e.name + " " + e.count).collect(Collectors.joining(", ", "[", "] 전체 " + total + "개"));
    }

    // ───────────────────────── 자식 JVM 쪽 ─────────────────────────
    static void child(String[] args) throws Exception {
        switch (args[1]) {
            case "audit" -> childAudit();
            case "svc" -> childSvc(args[2]);
            case "work" -> {
                int rounds = Integer.parseInt(args[2]);
                long t = System.nanoTime();
                long sum = 0;
                for (int r = 0; r < rounds; r++) {
                    Map<String, Integer> m = new java.util.HashMap<>();
                    for (int i = 0; i < 50_000; i++) m.put("k" + i, i);
                    sum += m.size();
                }
                System.out.println("work " + ms(t) + " " + sum);
            }
            default -> throw new IllegalArgumentException(args[1]);
        }
    }

    static void childSvc(String hook) throws Exception {
        HttpServer srv = HttpServer.create(new InetSocketAddress(LO, 0), 50);
        srv.setExecutor(Executors.newFixedThreadPool(4));
        srv.createContext("/health", ex -> reply(ex, 200, "ok"));
        srv.createContext("/slow", ex -> {
            try { Thread.sleep(600); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            reply(ex, 200, "done");
        });
        srv.createContext("/leak", ex -> {
            reply(ex, 202, "leaking");
            Thread.ofPlatform().name("leaker").start(() -> {
                List<long[]> hoard = new ArrayList<>();
                while (true) hoard.add(new long[64 * 1024]);
            });
        });
        srv.start();
        if (hook.equals("stop")) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                long t = System.nanoTime();
                System.out.println("hook start");
                srv.stop(5);   // 새 연결은 바로 막고, 처리 중인 교환이 끝나길 최대 5초 기다려요
                System.out.println("hook end " + ms(t) + "ms");
            }));
        }
        System.out.println("port " + srv.getAddress().getPort());
    }

    static void reply(HttpExchange ex, int code, String body) throws IOException {
        byte[] b = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(code, b.length);
        try (OutputStream o = ex.getResponseBody()) { o.write(b); }
    }

    // ───────────────────────── 부모 쪽 도구 ─────────────────────────
    record Run(int code, List<String> out, long ms) {}

    static ProcessBuilder pb(List<String> jvm, String... childArgs) {
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
        cmd.addAll(jvm);
        cmd.addAll(List.of("-cp", CLASSES.toString(), "ProdLab", "child"));
        cmd.addAll(List.of(childArgs));
        ProcessBuilder b = new ProcessBuilder(cmd).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        return b;
    }

    static Run run(List<String> jvm, String... childArgs) throws Exception {
        long t = System.nanoTime();
        Process p = pb(jvm, childArgs).start();
        List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        return new Run(p.waitFor(), out, ms(t));
    }

    /** 신호를 보내 볼 HTTP 서비스 자식. 출력은 줄 단위로 큐에 모아요. */
    static final class Svc {
        final Process p;
        final String base;
        final int port;
        final LinkedBlockingQueue<String> lines = new LinkedBlockingQueue<>();

        private Svc(Process p) throws Exception {
            this.p = p;
            Thread.ofPlatform().daemon().start(() -> {
                try (var r = p.inputReader(StandardCharsets.UTF_8)) {
                    String l;
                    while ((l = r.readLine()) != null) lines.add(l);
                } catch (IOException e) { /* 끝 */ }
            });
            String port = null;
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
            while (port == null && System.nanoTime() < deadline) {
                String l = lines.poll(100, TimeUnit.MILLISECONDS);
                if (l != null && l.startsWith("port ")) port = l.substring(5);
            }
            if (port == null) { kill(); throw new IllegalStateException("서비스가 안 떴어요"); }
            this.port = Integer.parseInt(port);
            this.base = "http://127.0.0.1:" + port;
        }

        static Svc start(List<String> jvm, String hook) throws Exception { return new Svc(pb(jvm, "svc", hook).start()); }

        List<String> drain(long waitMs) throws InterruptedException {
            Thread.sleep(waitMs);
            List<String> out = new ArrayList<>();
            lines.drainTo(out);
            return out;
        }

        void kill() throws InterruptedException {
            ProcessHandle h = p.toHandle();
            boolean isJava = h.info().command().map(c -> c.endsWith("/java")).orElse(true);
            if (h.isAlive() && isJava) p.destroyForcibly();
            p.waitFor(5, TimeUnit.SECONDS);
        }
    }

    /** HTTP 클라이언트의 재시도·예외 변환 없이, 소켓에서 받은 그대로 보기 */
    static String rawGet(int port, String path) {
        long t = System.nanoTime();
        try (Socket so = new Socket()) {
            so.connect(new InetSocketAddress(LO, port), 500);
            so.setSoTimeout(3000);
            so.getOutputStream().write(("GET " + path + " HTTP/1.1\r\nHost: x\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            byte[] all = so.getInputStream().readAllBytes();
            if (all.length == 0) return "응답 0바이트로 연결 끊김 (" + ms(t) + " ms)";
            return new String(all, StandardCharsets.US_ASCII).lines().findFirst().orElse("?") + " (" + ms(t) + " ms)";
        } catch (IOException e) {
            return e.getClass().getSimpleName() + ": " + e.getMessage() + " (" + ms(t) + " ms)";
        }
    }

    static void signal(Process p, String sig) throws Exception {
        new ProcessBuilder("kill", "-" + sig, String.valueOf(p.pid())).start().waitFor();
    }

    static String get(HttpClient c, String url, long timeoutMs) {
        long t = System.nanoTime();
        try {
            HttpResponse<String> r = c.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMillis(timeoutMs)).build(),
                    HttpResponse.BodyHandlers.ofString());
            return r.statusCode() + " " + r.body() + " (" + ms(t) + " ms)";
        } catch (Exception e) {
            return e.getClass().getSimpleName() + " (" + ms(t) + " ms)";
        }
    }

    static long ms(long t0) { return (System.nanoTime() - t0) / 1_000_000; }

    static String range(List<Long> v) { return v.stream().min(Long::compare).orElseThrow() + "~" + v.stream().max(Long::compare).orElseThrow(); }

    static String size(Path f) {
        try { return String.format("%,dKB", (Files.size(f) + 1023) >> 10); } catch (IOException e) { return "?"; }
    }

    static void p(String fmt, Object... a) { System.out.println(String.format(fmt, a)); }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
