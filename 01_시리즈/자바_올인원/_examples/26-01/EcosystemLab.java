import java.io.IOException;
import java.lang.module.ModuleDescriptor;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/** 26-01 생태계 지도 — 프레임워크들이 기대는 JDK의 바탕을 재 봐요. 파일은 work/에만 두고 지워요. */
public class EcosystemLab {
    static final Path W = Path.of("work");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            modulesAndServices();
            startup();
        } finally {
            clean();
        }
    }

    // ---------- ① JDK 안의 모듈과 서비스(SPI) ----------

    static void modulesAndServices() {
        System.out.println("① JDK " + Runtime.version().feature() + "의 모듈과 서비스 — 생태계가 기대는 '꽂는 자리'");
        var modules = ModuleLayer.boot().modules();
        long javaSe = modules.stream().filter(m -> m.getName().startsWith("java.")).count();
        long jdk = modules.stream().filter(m -> m.getName().startsWith("jdk.")).count();
        Map<String, Integer> providersByService = new TreeMap<>();
        for (Module m : modules) {
            ModuleDescriptor d = m.getDescriptor();
            for (ModuleDescriptor.Provides p : d.provides()) providersByService.merge(p.service(), p.providers().size(), Integer::sum);
        }
        Map<String, Integer> uses = new TreeMap<>();
        for (Module m : modules) for (String u : m.getDescriptor().uses()) uses.merge(u, 1, Integer::sum);
        System.out.println("  부트 계층 모듈 " + modules.size() + "개 (java.* " + javaSe + "개, jdk.* " + jdk + "개) | 서비스 인터페이스 "
                + providersByService.size() + "종, 구현 " + providersByService.values().stream().mapToInt(Integer::intValue).sum() + "개");
        for (String s : List.of("java.nio.file.spi.FileSystemProvider", "javax.tools.JavaCompiler", "java.util.spi.ToolProvider",
                "java.net.http.HttpClient", "javax.script.ScriptEngineFactory", "java.sql.Driver", "java.lang.System$LoggerFinder")) {
            System.out.printf("  %-38s JDK 안의 구현 %d개 | 쓰는(uses) 모듈 %d개%n", s, providersByService.getOrDefault(s, 0), uses.getOrDefault(s, 0));
        }
        List<String> tools = new ArrayList<>();
        java.util.ServiceLoader.load(ToolProvider.class).forEach(t -> tools.add(t.name()));
        tools.sort(null);
        System.out.println("  ToolProvider로 부를 수 있는 JDK 도구 " + tools.size() + "개: " + tools);
        System.out.println();
    }

    // ---------- ② 시작 시간: 프레임워크들이 다투는 숫자 ----------

    static final String APP = """
            import com.sun.net.httpserver.HttpServer;
            import java.net.*; import java.net.http.*;
            public class App {
                public static void main(String[] a) throws Exception {
                    long t0 = Long.parseLong(a[0]);
                    HttpServer s = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
                    s.createContext("/", ex -> { byte[] b = "ok".getBytes(); ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close(); });
                    s.start();
                    try (HttpClient c = HttpClient.newHttpClient()) {
                        var r = c.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/")).build(),
                                HttpResponse.BodyHandlers.ofString());
                        System.out.println(r.body() + " " + (System.currentTimeMillis() - t0));
                    }
                    s.stop(0);
                }
            }
            """;

    static void startup() throws Exception {
        System.out.println("② 시작 시간 — 작은 HTTP 서버를 띄워 요청 하나를 받고 끝날 때까지(프로세스 시작부터, 5번 평균)");
        Path src = W.resolve("src/App.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, APP);
        Path classes = W.resolve("classes");
        run(ToolProvider.findFirst("javac").orElseThrow(), "-d", classes.toString(), src.toString());
        Path jar = W.resolve("app.jar");
        run(ToolProvider.findFirst("jar").orElseThrow(), "--create", "--file", jar.toString(), "-C", classes.toString(), ".");
        String javaBin = ProcessHandle.current().info().command().orElseThrow();
        Path aot = W.resolve("app.aot");
        List<String> train = List.of(javaBin, "-XX:AOTCacheOutput=" + aot, "-cp", jar.toString(), "App", String.valueOf(System.currentTimeMillis()));
        String trainOut = exec(train);
        System.out.println("  AOT 캐시 만들기(훈련 실행, JDK 25 JEP 514) → " + trainOut.lines().filter(l -> l.startsWith("ok")).findFirst().orElse("?")
                + "ms, 캐시 파일 " + (Files.size(aot) >> 20) + "MB");
        String[][] variants = {
                {"CDS 끔(-Xshare:off)", "-Xshare:off"},
                {"기본(JDK의 CDS 사용)", null},
                {"C1만(-XX:TieredStopAtLevel=1)", "-XX:TieredStopAtLevel=1"},
                {"AOT 캐시(-XX:AOTCache)", "-XX:AOTCache=" + aot}};
        for (int warm = 0; warm < 2; warm++) {
            for (String[] v : variants) {
                long sumWall = 0, sumInner = 0;
                int n = warm == 0 ? 1 : 5;
                for (int i = 0; i < n; i++) {
                    List<String> cmd = new ArrayList<>(List.of(javaBin));
                    if (v[1] != null) cmd.add(v[1]);
                    long t0 = System.currentTimeMillis();
                    cmd.addAll(List.of("-cp", jar.toString(), "App", String.valueOf(t0)));
                    String out = exec(cmd);
                    long wall = System.currentTimeMillis() - t0;
                    String line = out.lines().filter(l -> l.startsWith("ok ")).findFirst().orElse("ok -1");
                    sumWall += wall;
                    sumInner += Long.parseLong(line.substring(3).strip());
                }
                if (warm == 1) System.out.printf("  %-30s 응답까지 %4d ms, 프로세스 끝까지 %4d ms%n", v[0], sumInner / n, sumWall / n);
            }
        }
    }

    static void run(ToolProvider tool, String... args) {
        int rc = tool.run(System.out, System.err, args);
        if (rc != 0) throw new IllegalStateException(tool.name() + " 실패 " + rc);
    }

    static String exec(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException(cmd + "\n" + out);
        return out;
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
