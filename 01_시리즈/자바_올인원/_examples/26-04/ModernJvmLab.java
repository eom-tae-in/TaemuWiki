import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 26-04 Spring Boot와 최신 JVM 기능 — ① 요청 처리 스레드 모델(톰캣 기본 풀 vs 가상 스레드),
 * ② synchronized 고정(JDK 21 vs JDK 25), ③ 26-03 미니 컨테이너를 jar로 묶어 AOT 캐시로 시작,
 * ④ 이 JDK에 없는 기능(CRaC·native-image) 확인. 파일은 work/에만 두고 지워요.
 */
public class ModernJvmLab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final Path JAVA21 = Path.of("/usr/lib/jvm/java-21-openjdk-amd64/bin/java");

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            threadModels();
            pinning();
            aotCache();
            missing();
        } finally {
            clean();
        }
    }

    // ---------- ① 요청 처리: 블로킹 '외부 호출' 50ms짜리 요청 1000개 ----------

    static void threadModels() throws Exception {
        System.out.println("① 요청 1000개, 각각 50ms 기다리는 외부 호출(블로킹) — CPU " + Runtime.getRuntime().availableProcessors() + "개");
        run("플랫폼 스레드 풀 200(톰캣 기본 maxThreads)", () -> Executors.newFixedThreadPool(200), 1000, 50, 0);
        run("가상 스레드(요청마다 하나)", Executors::newVirtualThreadPerTaskExecutor, 1000, 50, 0);
        run("플랫폼 스레드 풀 1000", () -> Executors.newFixedThreadPool(1000), 1000, 50, 0);
        System.out.println("  커넥션 풀이 20개뿐이면(Semaphore 20, 요청 400개):");
        run("  플랫폼 스레드 풀 200", () -> Executors.newFixedThreadPool(200), 400, 50, 20);
        run("  가상 스레드", Executors::newVirtualThreadPerTaskExecutor, 400, 50, 20);
        System.out.println();
    }

    interface Factory { ExecutorService make(); }

    static void run(String label, Factory f, int requests, int millis, int poolPermits) throws Exception {
        var mx = ManagementFactory.getThreadMXBean();
        for (int waited = 0; mx.getThreadCount() > 16 && waited < 5000; waited += 20) Thread.sleep(20);   // 앞 실험의 스레드가 끝나길 기다림
        System.gc();
        mx.resetPeakThreadCount();
        int before = mx.getThreadCount();
        Semaphore db = poolPermits > 0 ? new Semaphore(poolPermits) : null;
        long t0 = System.nanoTime();
        try (ExecutorService ex = f.make()) {
            for (int i = 0; i < requests; i++) {
                ex.submit(() -> {
                    if (db != null) db.acquireUninterruptibly();
                    try {
                        Thread.sleep(millis);           // DB·외부 API를 기다리는 시간
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        if (db != null) db.release();
                    }
                });
            }
        }
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.printf("  %-34s 걸린 시간 %5d ms | 처리량 %6.0f 요청/초 | OS 스레드 최고 %4d개(시작 전 %d개)%n",
                label, ms, requests * 1000.0 / ms, mx.getPeakThreadCount(), before);
    }

    // ---------- ② synchronized 안에서 기다리면: JDK 21은 캐리어 스레드를 붙잡음(고정), JDK 24+는 풀어 줌 ----------

    static final String PIN = """
            import java.util.concurrent.Executors;
            public class Pin {
                public static void main(String[] a) throws Exception {
                    int n = 100;
                    long t0 = System.nanoTime();
                    try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                        for (int i = 0; i < n; i++) {
                            Object lock = new Object();             // 요청마다 다른 락: 경합은 없어요
                            ex.submit(() -> {
                                synchronized (lock) {
                                    try { Thread.sleep(50); } catch (InterruptedException e) { }
                                }
                            });
                        }
                    }
                    long sync = (System.nanoTime() - t0) / 1_000_000;
                    t0 = System.nanoTime();
                    try (var ex = Executors.newVirtualThreadPerTaskExecutor()) {
                        for (int i = 0; i < n; i++) {
                            var lock = new java.util.concurrent.locks.ReentrantLock();
                            ex.submit(() -> {
                                lock.lock();
                                try { Thread.sleep(50); } catch (InterruptedException e) { } finally { lock.unlock(); }
                            });
                        }
                    }
                    long rl = (System.nanoTime() - t0) / 1_000_000;
                    System.out.println("JDK " + Runtime.version().feature() + " synchronized " + sync + " ms, ReentrantLock " + rl + " ms");
                }
            }
            """;

    static void pinning() throws Exception {
        System.out.println("② 가상 스레드 100개가 각자 synchronized 블록 안에서 50ms 기다리면(캐리어 스레드 = CPU 수)");
        Path src = W.resolve("pin/Pin.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, PIN);
        List<String> javas = new ArrayList<>();
        if (Files.exists(JAVA21)) javas.add(JAVA21.toString());
        javas.add(JAVA);
        for (String java : javas) {
            String out = exec(List.of(java, src.toString()));
            System.out.println("  " + out.lines().filter(l -> l.startsWith("JDK")).findFirst().orElse(out));
        }
        System.out.println();
    }

    // ---------- ③ 26-03의 미니 컨테이너 + 빈 1000개 앱을 jar로 묶어 AOT 캐시 ----------

    static final Pattern TOTAL = Pattern.compile("합계 ([\\d.]+) ms");
    static final Pattern SCANNED = Pattern.compile("클래스 파일 \\d+개 읽음, 후보 \\d+개");

    static void aotCache() throws Exception {
        System.out.println("③ 26-03 미니 컨테이너 + 클래스 2000개(빈 1000개) 앱 — 시작해서 컨테이너를 다 만들고 끝날 때까지(5번 평균)");
        Path fw = W.resolve("fw");
        javac(fw, "", sources(Path.of("../26-03/framework")));
        Path gen = W.resolve("gen-src");
        generate(gen, 2000);
        Path genClasses = W.resolve("gen");
        javac(genClasses, fw.toString(), sources(gen));
        Path fwJar = W.resolve("framework.jar");
        Path appJar = W.resolve("app.jar");
        jar(fwJar, fw);
        jar(appJar, genClasses);
        String jarCp = fwJar + java.io.File.pathSeparator + appJar;

        // 디렉터리 클래스 경로로 훈련하면?
        Path badAot = W.resolve("dir.aot");
        String dirOut = execAllowFail(List.of(JAVA, "-XX:AOTCacheOutput=" + badAot, "-cp", fw + java.io.File.pathSeparator + genClasses, "gen.ManyApp"));
        System.out.println("  클래스 경로가 폴더면 훈련 실행 결과: "
                + dirOut.lines().filter(l -> l.contains("rror") || l.contains("Cannot")).map(String::strip).toList());

        Path aot = W.resolve("app.aot");
        long t0 = System.nanoTime();
        exec(List.of(JAVA, "-XX:AOTCacheOutput=" + aot, "-cp", jarCp, "gen.ManyApp"));
        System.out.printf("  훈련 실행 + 캐시 만들기 %d ms, 캐시 파일 %d MB%n", (System.nanoTime() - t0) / 1_000_000, Files.size(aot) >> 20);

        String[][] variants = {
                {"CDS 끔(-Xshare:off)", "-Xshare:off"},
                {"기본(JDK의 CDS)", null},
                {"AOT 캐시(-XX:AOTCache)", "-XX:AOTCache=" + aot}};
        for (int round = 0; round < 2; round++) {
            for (String[] v : variants) {
                int n = round == 0 ? 1 : 5;
                long wall = 0;
                double inner = 0;
                for (int i = 0; i < n; i++) {
                    List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
                    if (v[1] != null) cmd.add(v[1]);
                    cmd.addAll(List.of("-cp", jarCp, "gen.ManyApp"));
                    long s = System.nanoTime();
                    String out = exec(cmd);
                    wall += (System.nanoTime() - s) / 1_000_000;
                    Matcher m = TOTAL.matcher(out);
                    if (!m.find()) throw new IllegalStateException(out);
                    if (round == 0 && v[1] == null) {
                        Matcher s2 = SCANNED.matcher(out);
                        if (s2.find()) System.out.println("  (jar 안에서 " + s2.group() + ")");
                    }
                    inner += Double.parseDouble(m.group(1));
                }
                if (round == 1) System.out.printf("  %-26s 컨테이너 합계 %6.1f ms | 프로세스 %5d ms%n", v[0], inner / n, wall / n);
            }
        }
        System.out.println();
    }

    static void generate(Path root, int n) throws IOException {
        Path src = root.resolve("gen");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ManyApp.java"), "package gen; public class ManyApp { public static void main(String[] a) { mini.Boot.run(ManyApp.class); } }");
        for (int i = 0; i < n; i++) {
            String body;
            if (i % 2 == 1) body = "package gen; public record Dto" + i + "(int id, String name) { }";
            else if (i == 0) body = "package gen; @mini.Annotations.Component public class B0 { public B0() { } }";
            else body = "package gen; @mini.Annotations.Component public class B" + i + " { public B" + i + "(B" + ((i / 2 - 1) / 2) * 2 + " p) { } }";
            Files.writeString(src.resolve((i % 2 == 1 ? "Dto" : "B") + i + ".java"), body);
        }
    }

    // ---------- ④ 이 JDK에는 없는 것 ----------

    static void missing() throws Exception {
        System.out.println("④ 이 JDK(OpenJDK " + Runtime.version() + ")에 없는 것");
        String crac = execAllowFail(List.of(JAVA, "-XX:CRaCCheckpointTo=" + W.resolve("cr"), "-version"));
        System.out.println("  CRaC 옵션 → " + crac.lines().filter(l -> l.startsWith("Unrecognized")).findFirst().orElse(crac.strip()));
        Path home = Path.of(System.getProperty("java.home"), "bin");
        System.out.println("  native-image 도구 → " + (Files.exists(home.resolve("native-image")) ? "있음" : "없음(GraalVM 배포판에만 있어요)"));
    }

    // ---------- 도우미 ----------

    static List<String> sources(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(p -> p.toString().endsWith(".java")).map(Path::toString).sorted().toList();
        }
    }

    static void javac(Path out, String cp, List<String> files) {
        List<String> a = new ArrayList<>(List.of("-d", out.toString()));
        if (!cp.isEmpty()) a.addAll(List.of("-cp", cp));
        a.addAll(files);
        if (ToolProvider.findFirst("javac").orElseThrow().run(System.out, System.err, a.toArray(String[]::new)) != 0) throw new IllegalStateException("javac");
    }

    static void jar(Path jar, Path dir) {
        if (ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "--create", "--file", jar.toString(), "-C", dir.toString(), ".") != 0)
            throw new IllegalStateException("jar");
    }

    static String exec(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (p.waitFor() != 0) throw new IllegalStateException(cmd + "\n" + out);
        return out;
    }

    static String execAllowFail(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
