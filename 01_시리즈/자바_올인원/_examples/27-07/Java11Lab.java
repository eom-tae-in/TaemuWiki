import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLServerSocket;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;
import com.sun.net.httpserver.HttpServer;
import jdk.jfr.Event;
import jdk.jfr.Name;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/**
 * 27-07 Java 11 — ① javac --release 10·11로 새 API·문법, Java EE·CORBA 모듈 제거 확인, ② 소스 파일 바로 실행(시간·shebang·--source),
 * ③ nestmates(access$ 우회 메서드와 리플렉션), ④ Epsilon·ZGC(실험 옵션, JDK 21과 25의 차이), ⑤ HttpClient(h2c 업그레이드 시도·비동기),
 * ⑥ JFR 공개와 사라진 것들, ⑦ 암호(ChaCha20-Poly1305·X25519·TLS 1.3). 파일은 work/에만 두고 지워요.
 */
public class Java11Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final Path HOME = Path.of(JAVA).getParent().getParent();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            sourceLauncher();
            nestmates();
            gcs();
            http();
            jfrAndRemoved();
            crypto();
        } finally {
            clean();
        }
    }

    // ---------- ① --release 10 · 11 ----------

    static final Map<String, String> API = new LinkedHashMap<>();
    static {
        API.put("\" a \".strip()", "class A { String f() { return \" a \".strip(); } }");
        API.put("\" \".isBlank()", "class A { boolean f() { return \" \".isBlank(); } }");
        API.put("\"a\\nb\".lines()", "class A { long f() { return \"a\\nb\".lines().count(); } }");
        API.put("\"ab\".repeat(3)", "class A { String f() { return \"ab\".repeat(3); } }");
        API.put("Files.readString(p)", "class A { String f(java.nio.file.Path p) throws Exception { return java.nio.file.Files.readString(p); } }");
        API.put("Path.of(\"a\")", "class A { Object f() { return java.nio.file.Path.of(\"a\"); } }");
        API.put("Optional.isEmpty()", "class A { boolean f(java.util.Optional<String> o) { return o.isEmpty(); } }");
        API.put("Predicate.not(...)", "class A { java.util.function.Predicate<String> f() { return java.util.function.Predicate.not(String::isEmpty); } }");
        API.put("(var a, var b) -> a + b", "class A { java.util.function.BinaryOperator<Integer> f() { return (var a, var b) -> a + b; } }");
        API.put("list.toArray(String[]::new)", "class A { String[] f(java.util.List<String> l) { return l.toArray(String[]::new); } }");
        API.put("Character.toString(65)", "class A { String f() { return Character.toString(65); } }");
        API.put("HttpClient.newHttpClient()", "class A { Object f() { return java.net.http.HttpClient.newHttpClient(); } }");
    }

    static final String[][] EE = {
            {"JAXB  javax.xml.bind", "java.xml.bind", "class A { Object f() throws Exception { return javax.xml.bind.JAXBContext.newInstance(A.class); } }"},
            {"@javax.annotation.PostConstruct", "java.xml.ws.annotation", "class A { @javax.annotation.PostConstruct void init() { } }"},
            {"CORBA org.omg.CORBA.ORB", "java.corba", "class A { Object f() { return org.omg.CORBA.ORB.init(); } }"},
            {"JAX-WS javax.xml.ws.Service", "java.xml.ws", "class A { Class<?> f() { return javax.xml.ws.Service.class; } }"},
    };

    static int seq;

    static String javac(String src, String... opts) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        List<String> a = new ArrayList<>(List.of(opts));
        a.addAll(List.of("-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString()));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        if (rc == 0) return err.toString().contains("warning") ? "O(경고)" : "O";
        return "X";
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 10 · 11 — 새 API·문법이 컴파일되나(O/X)");
        for (var e : API.entrySet()) {
            System.out.printf("  %-30s 10:%-4s 11:%s%n", e.getKey(), javac(e.getValue(), "--release", "10"), javac(e.getValue(), "--release", "11"));
        }
        System.out.println("  Java EE·CORBA 모듈(11에서 제거, JEP 320) — 8 | 10 | 10 + --add-modules | 11 | 11 + --add-modules");
        for (String[] r : EE) {
            System.out.printf("  %-32s %-3s| %-3s| %-3s| %-3s| %s%n", r[0], javac(r[2], "--release", "8"), javac(r[2], "--release", "10"),
                    javac(r[2], "--release", "10", "--add-modules", r[1]), javac(r[2], "--release", "11"), javac(r[2], "--release", "11", "--add-modules", r[1]));
        }
        String s = "  hi  ";
        System.out.println("  trim vs strip(앞뒤에 전각 공백 U+2003): trim 길이 " + s.trim().length() + ", strip 길이 " + s.strip().length()
                + " | \"a\\nb\\r\\nc\\n\".lines() " + "a\nb\r\nc\n".lines().count() + "줄");
        System.out.println();
    }

    // ---------- 자식 프로세스 ----------

    record Out(String text, long ms) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        long t = System.nanoTime();
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return new Out(out.strip(), (System.nanoTime() - t) / 1_000_000);
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String range(List<Long> v) {
        return v.stream().min(Long::compare).orElseThrow() + "~" + v.stream().max(Long::compare).orElseThrow() + "ms";
    }

    // ---------- ② 소스 파일 바로 실행 ----------

    static void sourceLauncher() throws Exception {
        System.out.println("② 소스 파일 바로 실행(11, JEP 330)");
        Path sf = W.resolve("sf");
        Files.createDirectories(sf);
        Files.writeString(sf.resolve("Tool.java"), """
                public class Hi {
                    public static void main(String[] a) { System.out.println("hi " + Helper.twice(21)); }
                }
                class Helper { static int twice(int x) { return x * 2; } }
                """);
        Out o = run(JAVA, sf.resolve("Tool.java").toString());
        long classFiles;
        try (Stream<Path> s = Files.list(sf)) { classFiles = s.filter(p -> p.toString().endsWith(".class")).count(); }
        System.out.println("  Tool.java(안에 public class Hi + class Helper): java로 바로 실행 → \"" + o.text() + "\", 폴더에 생긴 .class 파일 " + classFiles + "개");
        StringWriter jerr = new StringWriter();
        int jrc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(jerr), "-d", W.resolve("sfx").toString(), sf.resolve("Tool.java").toString());
        System.out.println("      같은 파일을 javac로 컴파일 → rc=" + jrc + " " + jerr.toString().lines().findFirst().orElse("").replace(sf.resolve("Tool.java").toString(), "Tool.java"));

        Path cls = W.resolve("sfc");
        Files.createDirectories(cls);
        Path hiSrc = W.resolve("sfh");
        Files.createDirectories(hiSrc);
        Files.copy(sf.resolve("Tool.java"), hiSrc.resolve("Hi.java"));
        ToolProvider.findFirst("javac").orElseThrow().run(System.out, System.err, "-d", cls.toString(), hiSrc.resolve("Hi.java").toString());
        List<Long> src = new ArrayList<>(), pre = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            src.add(run(JAVA, sf.resolve("Tool.java").toString()).ms());
            pre.add(run(JAVA, "-cp", cls.toString(), "Hi").ms());
        }
        System.out.println("  시작~끝 시간(3번): 소스 파일 실행 " + range(src) + " | 미리 컴파일한 클래스 실행 " + range(pre));

        String body = """
                public class Script { public static void main(String[] a) { System.out.println("script " + new Point(1, 2)); } }
                record Point(int x, int y) { }
                """;
        for (String rel : List.of("11", "25")) {
            Path f = W.resolve("sf").resolve("pt" + rel);
            Files.writeString(f, "#!" + JAVA + " --source " + rel + "\n" + body);
            Files.setPosixFilePermissions(f, PosixFilePermissions.fromString("rwx------"));
            String out = run(f.toAbsolutePath().toString()).text();
            String first = out.lines().filter(l -> l.contains("error") || l.startsWith("script")).findFirst().orElse(out);
            System.out.println("  shebang \"#!…/java --source " + rel + "\" 파일(record 사용)을 바로 실행 → " + first.replace(f.toAbsolutePath().toString(), "pt" + rel));
        }
        String flipped = """
                record Point(int x, int y) { }
                public class Script { public static void main(String[] a) { System.out.println("script " + new Point(1, 2)); } }
                """;
        Path fj = W.resolve("sf").resolve("First.java");
        Files.writeString(fj, flipped);
        if (Files.exists(Path.of(J21))) System.out.println("  record를 맨 위로 옮긴 First.java · JDK 21 → " + run(J21, fj.toString()).text().lines().findFirst().orElse(""));
        System.out.println("  record를 맨 위로 옮긴 First.java · JDK 25 → " + run(JAVA, fj.toString()).text().lines().findFirst().orElse(""));
        Path fs = W.resolve("sf").resolve("flip");
        Files.writeString(fs, "#!" + JAVA + " --source 25\n" + flipped);
        Files.setPosixFilePermissions(fs, PosixFilePermissions.fromString("rwx------"));
        System.out.println("  같은 내용을 확장자 없는 shebang 파일로 · JDK 25 → " + run(fs.toAbsolutePath().toString()).text().lines().findFirst().orElse(""));
        System.out.println();
    }

    // ---------- ③ nestmates ----------

    static void nestmates() throws Exception {
        System.out.println("③ nestmates(11, JEP 181) — 중첩 클래스가 바깥의 private을 쓸 때");
        String src = """
                public class Outer {
                    private int secret = 7;
                    private int bump() { return ++secret; }
                    class Inner {
                        int peek() { return secret + bump(); }
                        String reflect() {
                            try {
                                java.lang.reflect.Method m = Outer.class.getDeclaredMethod("bump");
                                return "리플렉션 호출 성공 " + m.invoke(Outer.this);
                            } catch (Exception e) { return e.getClass().getSimpleName(); }
                        }
                    }
                    public static void main(String[] a) {
                        Inner in = new Outer().new Inner();
                        String host;
                        try { host = ((Class<?>) Class.class.getMethod("getNestHost").invoke(Inner.class)).getSimpleName(); } catch (Exception e) { host = "?"; }
                        System.out.print(in.peek() + " / " + in.reflect() + " / getNestHost()=" + host);
                    }
                }
                """;
        for (String rel : List.of("10", "11")) {
            Path dir = W.resolve("nest" + rel);
            Files.createDirectories(dir);
            Files.writeString(dir.resolve("Outer.java"), src);
            ToolProvider.findFirst("javac").orElseThrow().run(System.out, System.err, "--release", rel, "-Xlint:-options", "-d", dir.toString(), dir.resolve("Outer.java").toString());
            StringWriter jp = new StringWriter();
            ToolProvider.findFirst("javap").orElseThrow().run(new PrintWriter(jp), new PrintWriter(new StringWriter()), "-p", "-v", dir.resolve("Outer.class").toString());
            List<String> access = jp.toString().lines().map(String::strip).filter(l -> l.matches("static .*access\\$\\d+\\(.*\\);"))
                    .map(l -> l.replace("static ", "").replace(";", "")).toList();
            boolean nestAttr = jp.toString().contains("NestMembers");
            long size = Files.size(dir.resolve("Outer.class"));
            Out o = run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", dir.toString(), "Outer");
            System.out.println("  --release " + rel + ": Outer.class " + size + "바이트, 우회 메서드 " + access.size() + "개" + (access.isEmpty() ? "" : " " + access)
                    + ", NestMembers 속성 " + (nestAttr ? "있음" : "없음"));
            System.out.println("      실행(JDK 25) → " + o.text());
        }
        System.out.println();
    }

    // ---------- ④ Epsilon · ZGC ----------

    static void gcs() throws Exception {
        System.out.println("④ Epsilon(11, 실험)과 ZGC(11 실험 → 15 정식 → 21 세대별 → 24 세대별만)");
        Path g = W.resolve("gc");
        Files.createDirectories(g);
        Files.writeString(g.resolve("Alloc.java"), """
                public class Alloc {
                    static byte[] sink;
                    public static void main(String[] a) {
                        long t = System.nanoTime();
                        for (int i = 0; i < 1024; i++) { sink = new byte[1 << 20]; if (i % 8 == 7) System.out.println(i + 1); }
                        long gcs = 0;
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) gcs += Math.max(0, b.getCollectionCount());
                        System.out.println("done " + (System.nanoTime() - t) / 1_000_000 + "ms gc=" + gcs);
                    }
                }
                """);
        Files.writeString(g.resolve("GcNames.java"), """
                public class GcNames {
                    public static void main(String[] a) {
                        var n = new java.util.ArrayList<String>();
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) n.add(b.getName());
                        System.out.println(n);
                    }
                }
                """);
        String alloc = g.resolve("Alloc.java").toString();
        Out noUnlock = run(JAVA, "-XX:+UseEpsilonGC", "-version");
        System.out.println("  JDK 25 -XX:+UseEpsilonGC만 → " + noUnlock.text().lines().findFirst().orElse(""));
        String[][] cases = {
                {"G1, 힙 64MB", "-XX:+UseG1GC", "-Xmx64m"},
                {"Epsilon, 힙 64MB", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC", "-Xmx64m"},
                {"Epsilon, 힙 1200MB", "-XX:+UnlockExperimentalVMOptions", "-XX:+UseEpsilonGC", "-Xmx1200m"},
        };
        for (String[] c : cases) {
            List<String> cmd = new ArrayList<>(List.of(JAVA));
            cmd.addAll(List.of(c).subList(1, c.length));
            cmd.add(alloc);
            Out o = run(cmd);
            List<String> ls = o.text().lines().toList();
            String last = ls.stream().filter(l -> l.matches("\\d+")).reduce((a, b) -> b).orElse("0");
            String end = ls.stream().filter(l -> l.startsWith("done")).findFirst()
                    .orElse(ls.stream().filter(l -> l.contains("OutOfMemoryError")).findFirst().map(l -> "OutOfMemoryError").orElse("?"));
            System.out.println("  1MB 배열 1024개(쓰레기 1GB) 할당 · " + c[0] + " → " + last + "MB까지 할당, " + end);
        }
        String names = g.resolve("GcNames.java").toString();
        if (Files.exists(Path.of(J21))) {
            System.out.println("  JDK 21 -XX:+UseZGC → " + run(J21, "-XX:+UseZGC", names).text());
            System.out.println("  JDK 21 -XX:+UseZGC -XX:+ZGenerational → " + run(J21, "-XX:+UseZGC", "-XX:+ZGenerational", names).text());
        }
        System.out.println("  JDK 25 -XX:+UseZGC → " + run(JAVA, "-XX:+UseZGC", names).text());
        System.out.println("  JDK 25 -XX:+UseZGC -XX:-ZGenerational → " + run(JAVA, "-XX:+UseZGC", "-XX:-ZGenerational", names).text().replace("\n", " | "));
        System.out.println();
    }

    // ---------- ⑤ HttpClient ----------

    static void http() throws Exception {
        System.out.println("⑤ HttpClient(9·10 인큐베이터 → 11 정식, JEP 321) — 내 컴퓨터 안의 서버(HTTP/1.1 전용)에 요청");
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 64);
        Map<String, String> firstHeaders = new ConcurrentHashMap<>();
        Set<Integer> ports = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(20);
        server.setExecutor(pool);
        server.createContext("/slow", ex -> {
            ports.add(ex.getRemoteAddress().getPort());
            try { Thread.sleep(100); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            byte[] b = "ok".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        });
        server.createContext("/hi", ex -> {
            String key = ex.getRequestURI().getQuery();
            firstHeaders.put(key, String.valueOf(ex.getRequestHeaders().getFirst("Upgrade")));
            byte[] b = "hi".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, b.length);
            try (OutputStream os = ex.getResponseBody()) { os.write(b); }
        });
        server.start();
        String base = "http://127.0.0.1:" + server.getAddress().getPort();
        try {
            HttpClient h2 = HttpClient.newHttpClient();
            HttpClient h1 = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
            var r2 = h2.send(HttpRequest.newBuilder(URI.create(base + "/hi?default")).build(), HttpResponse.BodyHandlers.ofString());
            var r1 = h1.send(HttpRequest.newBuilder(URI.create(base + "/hi?h1")).build(), HttpResponse.BodyHandlers.ofString());
            System.out.println("  기본 클라이언트(version=" + h2.version() + "): 보낸 Upgrade 헤더 " + firstHeaders.get("default") + ", 응답 버전 " + r2.version());
            System.out.println("  HTTP_1_1 지정 클라이언트: 보낸 Upgrade 헤더 " + firstHeaders.get("h1") + ", 응답 버전 " + r1.version());

            List<Long> seqT = new ArrayList<>(), asyncT = new ArrayList<>();
            List<Integer> conns = new ArrayList<>();
            for (int round = 0; round < 2; round++) {
                long t = System.nanoTime();
                for (int i = 0; i < 10; i++) h1.send(HttpRequest.newBuilder(URI.create(base + "/slow")).build(), HttpResponse.BodyHandlers.ofString());
                seqT.add((System.nanoTime() - t) / 1_000_000);
                HttpClient fresh = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
                ports.clear();
                t = System.nanoTime();
                List<CompletableFuture<HttpResponse<String>>> fs = new ArrayList<>();
                for (int i = 0; i < 10; i++) fs.add(fresh.sendAsync(HttpRequest.newBuilder(URI.create(base + "/slow")).build(), HttpResponse.BodyHandlers.ofString()));
                CompletableFuture.allOf(fs.toArray(CompletableFuture[]::new)).join();
                asyncT.add((System.nanoTime() - t) / 1_000_000);
                conns.add(ports.size());
            }
            System.out.println("  서버가 100ms 걸리는 요청 10개: send 차례로 " + range(seqT) + " | sendAsync 한꺼번에 " + range(asyncT) + "(연결 " + conns + "개)");
        } finally {
            server.stop(0);
            pool.shutdownNow();
        }
        System.out.println();
    }

    // ---------- ⑥ JFR과 사라진 것들 ----------

    @Name("lab.Order")
    static class OrderEvent extends Event {
        int amount;
    }

    static void jfrAndRemoved() throws Exception {
        System.out.println("⑥ JFR 오픈소스화(11, JEP 328)와 11 이후 사라진 것들");
        Path file = W.resolve("rec.jfr");
        try (Recording r = new Recording()) {
            r.enable("lab.Order");
            r.start();
            for (int i = 1; i <= 1000; i++) {
                OrderEvent e = new OrderEvent();
                e.amount = i;
                e.commit();
            }
            r.stop();
            r.dump(file);
        }
        long count = 0, sum = 0;
        for (RecordedEvent e : RecordingFile.readAllEvents(file)) {
            if (e.getEventType().getName().equals("lab.Order")) { count++; sum += e.getInt("amount"); }
        }
        System.out.println("  사용자 이벤트 lab.Order 1000번 기록 → 파일 " + Files.size(file) / 1024 + "KB에서 " + count + "개 읽음, amount 합 " + sum);
        List<Double> off = new ArrayList<>();
        for (int round = 0; round < 3; round++) {
            long t = System.nanoTime();
            for (int i = 0; i < 2_000_000; i++) { OrderEvent e = new OrderEvent(); e.amount = i; e.commit(); }
            off.add((System.nanoTime() - t) / 2_000_000.0);
        }
        System.out.printf("  기록 중이 아닐 때 이벤트 commit 1번 비용: %.1f~%.1fns(꺼진 이벤트는 거의 공짜)%n",
                off.stream().min(Double::compare).orElseThrow(), off.stream().max(Double::compare).orElseThrow());

        List<String> gone = new ArrayList<>();
        for (String[] m : new String[][] {{"destroy"}, {"stop", "java.lang.Throwable"}, {"stop"}}) {
            try {
                Method md = m.length == 1 ? Thread.class.getMethod(m[0]) : Thread.class.getMethod(m[0], Class.forName(m[1]));
                String r;
                try { md.invoke(new Thread(() -> { })); r = "호출됨"; } catch (java.lang.reflect.InvocationTargetException ex) { r = ex.getCause().getClass().getSimpleName(); }
                gone.add("Thread." + m[0] + (m.length == 1 ? "()" : "(Throwable)") + " 있음→" + r);
            } catch (NoSuchMethodException ex) {
                gone.add("Thread." + m[0] + (m.length == 1 ? "()" : "(Throwable)") + " 없음");
            }
        }
        System.out.println("  " + gone);
        Object js = new javax.script.ScriptEngineManager().getEngineByName("javascript");
        String pack;
        try { Class.forName("java.util.jar.Pack200"); pack = "있음"; } catch (ClassNotFoundException e) { pack = "ClassNotFoundException"; }
        String jaxb;
        try { Class.forName("javax.xml.bind.JAXBContext"); jaxb = "있음"; } catch (ClassNotFoundException e) { jaxb = "ClassNotFoundException"; }
        System.out.println("  자바스크립트 엔진(Nashorn) " + js + ", 모듈 jdk.scripting.nashorn " + ModuleLayer.boot().findModule("jdk.scripting.nashorn").isPresent()
                + " | Pack200 " + pack + " | JAXB " + jaxb);
        System.out.println("  지금 JDK를 만든 곳: java.vendor=" + System.getProperty("java.vendor") + ", java.vm.vendor=" + System.getProperty("java.vm.vendor")
                + ", IMPLEMENTOR=" + releaseValue(HOME, "IMPLEMENTOR"));
        System.out.println();
    }

    static String releaseValue(Path home, String key) throws IOException {
        Path rel = home.resolve("release");
        if (!Files.exists(rel)) return "(release 파일 없음)";
        return Files.readAllLines(rel).stream().filter(l -> l.startsWith(key + "=")).map(l -> l.substring(key.length() + 1)).findFirst().orElse("(없음)");
    }

    // ---------- ⑦ 암호 ----------

    static void crypto() throws Exception {
        System.out.println("⑦ 11의 암호: ChaCha20-Poly1305(JEP 329) · X25519(JEP 324) · TLS 1.3(JEP 332)");
        SecretKey key = KeyGenerator.getInstance("ChaCha20").generateKey();
        byte[] nonce = new byte[12];
        new SecureRandom().nextBytes(nonce);
        Cipher enc = Cipher.getInstance("ChaCha20-Poly1305");
        enc.init(Cipher.ENCRYPT_MODE, key, new IvParameterSpec(nonce));
        byte[] plain = "order#42 amount=1200".getBytes(StandardCharsets.UTF_8);
        byte[] ct = enc.doFinal(plain);
        Cipher dec = Cipher.getInstance("ChaCha20-Poly1305");
        dec.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(nonce));
        String back = new String(dec.doFinal(ct), StandardCharsets.UTF_8);
        ct[3] ^= 1;
        String tamper;
        try {
            Cipher d2 = Cipher.getInstance("ChaCha20-Poly1305");
            d2.init(Cipher.DECRYPT_MODE, key, new IvParameterSpec(nonce));
            d2.doFinal(ct);
            tamper = "통과";
        } catch (AEADBadTagException e) { tamper = "AEADBadTagException"; }
        System.out.println("  ChaCha20-Poly1305: 평문 " + plain.length + "바이트 → 암호문 " + ct.length + "바이트(태그 16), 복호화 \"" + back + "\", 1비트 바꾸면 " + tamper);

        KeyPairGenerator kpg = KeyPairGenerator.getInstance("X25519");
        KeyPair a = kpg.generateKeyPair(), b = kpg.generateKeyPair();
        KeyAgreement ka = KeyAgreement.getInstance("X25519");
        ka.init(a.getPrivate());
        ka.doPhase(b.getPublic(), true);
        byte[] sa = ka.generateSecret();
        KeyAgreement kb = KeyAgreement.getInstance("X25519");
        kb.init(b.getPrivate());
        kb.doPhase(a.getPublic(), true);
        byte[] sb = kb.generateSecret();
        System.out.println("  X25519: 양쪽이 만든 공유 비밀 " + sa.length + "바이트, 같은가? " + java.util.Arrays.equals(sa, sb) + ", 공개 키 인코딩 " + a.getPublic().getEncoded().length + "바이트");

        System.out.println("  기본 TLS 프로토콜 " + List.of(SSLContext.getDefault().getDefaultSSLParameters().getProtocols()));
        Path ks = W.resolve("ks.p12");
        Out kt = run(HOME.resolve("bin/keytool").toString(), "-genkeypair", "-alias", "lab", "-keyalg", "EC", "-groupname", "secp256r1",
                "-dname", "CN=localhost", "-validity", "1", "-storetype", "PKCS12", "-keystore", ks.toString(), "-storepass", "changeit", "-keypass", "changeit");
        if (!Files.exists(ks)) { System.out.println("  keytool 실패: " + kt.text()); return; }
        KeyStore store = KeyStore.getInstance("PKCS12");
        try (InputStream in = Files.newInputStream(ks)) { store.load(in, "changeit".toCharArray()); }
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(store, "changeit".toCharArray());
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(store);
        SSLContext ctx = SSLContext.getInstance("TLS");
        ctx.init(kmf.getKeyManagers(), tmf.getTrustManagers(), null);
        try (SSLServerSocket ss = (SSLServerSocket) ctx.getServerSocketFactory().createServerSocket(0, 8, java.net.InetAddress.getLoopbackAddress())) {
            Thread srv = new Thread(() -> {
                for (int i = 0; i < 2; i++) {
                    try (SSLSocket s = (SSLSocket) ss.accept()) {
                        int x = s.getInputStream().read();
                        s.getOutputStream().write(x + 1);
                        s.getOutputStream().flush();
                    } catch (IOException e) { return; }
                }
            });
            srv.start();
            for (String[] protos : new String[][] {{"TLSv1.3", "TLSv1.2"}, {"TLSv1.2"}}) {
                try (SSLSocket c = (SSLSocket) ctx.getSocketFactory().createSocket(java.net.InetAddress.getLoopbackAddress(), ss.getLocalPort())) {
                    c.setEnabledProtocols(protos);
                    long t = System.nanoTime();
                    c.startHandshake();
                    long ms = (System.nanoTime() - t) / 1_000_000;
                    c.getOutputStream().write(41);
                    c.getOutputStream().flush();
                    int r = c.getInputStream().read();
                    System.out.println("  클라이언트 허용 " + List.of(protos) + " → 협상 " + c.getSession().getProtocol() + ", " + c.getSession().getCipherSuite()
                            + ", 응답 " + r + ", 핸드셰이크 " + ms + "ms");
                }
            }
            srv.join(5000);
        }
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
