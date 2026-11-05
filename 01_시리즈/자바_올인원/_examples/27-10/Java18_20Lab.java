import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.ref.Cleaner;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;

/**
 * 27-10 Java 18~20 — ① javac --release 17~21, ② 기본 UTF-8(JEP 400)과 stdout.encoding·COMPAT, ③ jwebserver의 API SimpleFileServer,
 * ④ javadoc @snippet, ⑤ finalization 제거 예고(--finalization=disabled, Cleaner), ⑥ 리플렉션의 메서드 핸들 재구현(JDK 21 옛 경로 옵션),
 * ⑦ 주소 해석 SPI로 테스트용 이름 풀기. 파일은 work/에만 두고 지워요.
 */
public class Java18_20Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            utf8();
            fileServer();
            snippet();
            finalization();
            reflection();
            resolver();
        } finally {
            clean();
        }
    }

    // ---------- ① --release 17 ~ 21 ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("SimpleFileServer (18)", "class A { Object f() { return com.sun.net.httpserver.SimpleFileServer.OutputLevel.INFO; } }");
        SNIPPETS.put("finalize() 재정의", "class A { @Override protected void finalize() { } }");
        SNIPPETS.put("HashMap.newHashMap(4) (19)", "class A { Object f() { return java.util.HashMap.newHashMap(4); } }");
        SNIPPETS.put("Locale.of(\"ko\", \"KR\") (19)", "class A { Object f() { return java.util.Locale.of(\"ko\", \"KR\"); } }");
        SNIPPETS.put("new java.net.URL(\"http://a\")", "class A { Object f() throws Exception { return new java.net.URL(\"http://a\"); } }");
        SNIPPETS.put("Thread.ofVirtual() (19·20 미리보기)", "class A { Object f() { return Thread.ofVirtual(); } }");
        SNIPPETS.put("record 패턴 o instanceof P(int x)", "class A { record P(int x) { } int f(Object o) { return o instanceof P(int x) ? x : 0; } }");
        SNIPPETS.put("switch (o) { case String s -> … }", "class A { int f(Object o) { return switch (o) { case String s -> s.length(); default -> 0; }; } }");
    }

    static int seq;

    static String javac(String src, String rel) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                "--release", rel, "-Xlint:all,-options,-serial", "-d", dir.toString(), dir.resolve("A.java").toString());
        if (rc != 0) return "X";
        List<String> cats = err.toString().lines().filter(l -> l.contains("warning: [")).map(l -> l.replaceAll(".*warning: \\[(\\w+)\\].*", "$1")).distinct().toList();
        return cats.isEmpty() ? "O" : "O:" + String.join(",", cats);
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 17 ~ 21 (-Xlint:all, O:경고종류)");
        System.out.printf("  %-36s %-15s%-15s%-15s%-15s%s%n", "", "17", "18", "19", "20", "21");
        for (var e : SNIPPETS.entrySet()) {
            StringBuilder row = new StringBuilder();
            for (int rel = 17; rel <= 21; rel++) row.append(String.format("%-15s", javac(e.getValue(), String.valueOf(rel))));
            System.out.printf("  %-36s %s%n", e.getKey(), row.toString().strip());
        }
        System.out.println();
    }

    // ---------- 자식 ----------

    record Out(String text, int rc) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        byte[] raw = p.getInputStream().readAllBytes();
        return new Out(new String(raw, StandardCharsets.UTF_8).strip(), p.waitFor());
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    // ---------- ② UTF-8 ----------

    static void utf8() throws Exception {
        System.out.println("② 기본 UTF-8(18, JEP 400) — 이 컴퓨터의 로캘은 POSIX(ASCII)예요");
        Path d = W.resolve("enc");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Enc.java"), """
                import java.io.*;
                import java.nio.charset.Charset;
                public class Enc {
                    public static void main(String[] a) throws Exception {
                        String ko = "\\uC548\\uB155";
                        File f = new File(a[0]);
                        try (Writer w = new FileWriter(f)) { w.write(ko); }
                        String back;
                        try (BufferedReader r = new BufferedReader(new FileReader(f))) { back = r.readLine(); }
                        System.err.println("default=" + Charset.defaultCharset() + " native=" + System.getProperty("native.encoding")
                                + " stdout=" + System.getProperty("stdout.encoding") + " | FileWriter 바이트 " + f.length()
                                + " | 다시 읽은 것이 원문과 같나 " + ko.equals(back));
                        System.out.println(ko);
                    }
                }
                """);
        compile(d.resolve("o"), "--release", "17", d.resolve("Enc.java").toString());
        String[][] cases = {{"JDK 25 기본", JAVA}, {"JDK 25 -Dfile.encoding=COMPAT", JAVA, "-Dfile.encoding=COMPAT"},
                {"JDK 25 -Dstdout.encoding=UTF-8", JAVA, "-Dstdout.encoding=UTF-8"}, {"JDK 21 기본", J21}};
        int i = 0;
        for (String[] c : cases) {
            if (!Files.exists(Path.of(c[1]))) continue;
            List<String> cmd = new ArrayList<>(List.of(c[1]));
            for (int k = 2; k < c.length; k++) cmd.add(c[k]);
            cmd.addAll(List.of("-Dsun.stderr.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", d.resolve("o").toString(), "Enc", d.resolve("f" + (i++) + ".txt").toString()));
            Out o = run(cmd);
            List<String> ls = o.text().lines().toList();
            String info = ls.stream().filter(l -> l.startsWith("default=")).findFirst().orElse("?");
            String printed = ls.stream().filter(l -> !l.startsWith("default=")).findFirst().orElse("");
            System.out.println("  " + c[0] + " → " + info + " | System.out으로 찍은 \"안녕\" → \"" + printed + "\"");
        }
        System.out.println();
    }

    // ---------- ③ SimpleFileServer ----------

    static void fileServer() throws Exception {
        System.out.println("③ jwebserver(18, JEP 408) — 정적 파일만 내주는 개발용 서버, API는 SimpleFileServer");
        Path www = W.resolve("www").toAbsolutePath();
        Files.createDirectories(www.resolve("docs"));
        Files.writeString(www.resolve("index.html"), "<h1>hello</h1>");
        Files.writeString(www.resolve("docs/a.txt"), "a");
        HttpServer server = SimpleFileServer.createFileServer(new InetSocketAddress("127.0.0.1", 0), www, SimpleFileServer.OutputLevel.NONE);
        server.start();
        try {
            HttpClient c = HttpClient.newHttpClient();
            String base = "http://127.0.0.1:" + server.getAddress().getPort();
            for (String[] req : new String[][] {{"GET", "/"}, {"GET", "/docs/"}, {"GET", "/nope.txt"}, {"POST", "/index.html"}, {"HEAD", "/index.html"}}) {
                HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + req[1]));
                b = switch (req[0]) {
                    case "POST" -> b.POST(HttpRequest.BodyPublishers.ofString("x"));
                    case "HEAD" -> b.method("HEAD", HttpRequest.BodyPublishers.noBody());
                    default -> b.GET();
                };
                HttpResponse<String> r = c.send(b.build(), HttpResponse.BodyHandlers.ofString());
                String body = r.body().replaceAll("\\s+", " ");
                if (body.length() > 60) body = body.substring(0, 60) + "…";
                System.out.println("  " + req[0] + " " + req[1] + " → " + r.statusCode() + " " + r.headers().firstValue("content-type").orElse("-") + " | " + body);
            }
        } finally {
            server.stop(0);
        }
        Path bin = Path.of(JAVA).getParent().resolve("jwebserver");
        System.out.println("  bin/jwebserver 있음? " + Files.exists(bin) + " (명령줄: jwebserver -p 8000 -d <폴더>, 기본 127.0.0.1에만 열림)");
        System.out.println();
    }

    // ---------- ④ @snippet ----------

    static void snippet() throws IOException {
        System.out.println("④ javadoc @snippet(18, JEP 413) — 예제 코드를 문서에 검사 가능한 형태로");
        Path src = W.resolve("doc/src/shop");
        Files.createDirectories(src.resolve("snippet-files"));
        Files.writeString(src.resolve("Cart.java"), """
                package shop;

                /**
                 * 장바구니.
                 * {@snippet :
                 * Cart cart = new Cart();
                 * cart.add(1200); // @highlight substring="add"
                 * int total = cart.total(); // @link substring="total" target="#total()"
                 * }
                 * 외부 파일의 구간도 가져와요:
                 * {@snippet file="Demo.java" region="use"}
                 */
                public class Cart {
                    private int sum;
                    /** 더하기. @param price 가격 */
                    public void add(int price) { sum += price; }
                    /** 합계. @return 합 */
                    public int total() { return sum; }
                }
                """);
        Files.writeString(src.resolve("snippet-files/Demo.java"), """
                class Demo {
                    void demo() {
                        // @start region="use"
                        var c = new shop.Cart();
                        c.add(500);
                        // @end
                    }
                }
                """);
        Path out = W.resolve("doc/out");
        StringWriter log = new StringWriter();
        int rc = ToolProvider.findFirst("javadoc").orElseThrow().run(new PrintWriter(log), new PrintWriter(log),
                "-quiet", "-d", out.toString(), "--source-path", W.resolve("doc/src").toString(), "shop");
        String html = Files.readString(out.resolve("shop/Cart.html"));
        long snippets = html.split("class=\"snippet\"", -1).length - 1;
        boolean highlight = html.contains("<span class=\"bold\">add</span>") || html.contains("class=\"bold\"");
        boolean link = html.contains("href=\"#total()\"");
        boolean region = html.contains("c.add(500);");
        boolean markersGone = !html.contains("@highlight") && !html.contains("@start");
        System.out.println("  javadoc 종료 코드 " + rc + " | 생성된 snippet 블록 " + snippets + "개, 강조 " + highlight + ", 링크 " + link + ", 외부 파일 구간 " + region
                + ", 표시 주석은 지워짐 " + markersGone);
        System.out.println();
    }

    // ---------- ⑤ finalization ----------

    static void finalization() throws Exception {
        System.out.println("⑤ finalization 제거 예고(18, JEP 421) — finalize() vs Cleaner, 그리고 --finalization=disabled");
        Path d = W.resolve("fin");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Fin.java"), """
                import java.lang.ref.Cleaner;
                import java.util.concurrent.atomic.AtomicInteger;
                public class Fin {
                    static final AtomicInteger finalized = new AtomicInteger(), cleaned = new AtomicInteger();
                    static final Cleaner CLEANER = Cleaner.create();
                    static class WithFinalize { byte[] pad = new byte[64]; @Override protected void finalize() { finalized.incrementAndGet(); } }
                    static class WithCleaner { byte[] pad = new byte[64]; WithCleaner() { CLEANER.register(this, cleaned::incrementAndGet); } }
                    public static void main(String[] a) throws Exception {
                        int n = 200_000;
                        long t = System.nanoTime();
                        for (int i = 0; i < n; i++) { if (a[0].equals("finalize")) new WithFinalize(); else new WithCleaner(); }
                        long allocMs = (System.nanoTime() - t) / 1_000_000;
                        for (int i = 0; i < 20 && finalized.get() + cleaned.get() < n; i++) { System.gc(); Thread.sleep(50); }
                        System.out.print(a[0] + " 객체 " + n + "개 만들기 " + allocMs + "ms, GC 뒤 정리된 수 finalize=" + finalized.get() + " cleaner=" + cleaned.get()
                                + " | Runtime.version " + Runtime.version().feature());
                    }
                }
                """);
        compile(d.resolve("o"), "--release", "17", d.resolve("Fin.java").toString());
        System.out.println("  기본                    → " + run(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx256m", "-cp", d.resolve("o").toString(), "Fin", "finalize").text());
        System.out.println("  --finalization=disabled → " + run(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx256m", "--finalization=disabled", "-cp", d.resolve("o").toString(), "Fin", "finalize").text());
        System.out.println("  Cleaner                 → " + run(JAVA, "-Dstdout.encoding=UTF-8", "-Xmx256m", "-cp", d.resolve("o").toString(), "Fin", "cleaner").text());
        Cleaner cl = Cleaner.create();
        int[] runs = {0};
        Cleaner.Cleanable c = cl.register(new Object(), () -> runs[0]++);
        c.clean();
        c.clean();
        System.out.println("  Cleanable.clean()을 두 번 불러도 정리 동작은 " + runs[0] + "번(try-with-resources의 close에서 부르는 패턴)");
        System.out.println();
    }

    // ---------- ⑥ 리플렉션 재구현 ----------

    static void reflection() throws Exception {
        System.out.println("⑥ 핵심 리플렉션을 메서드 핸들로 재구현(18, JEP 416) — Method.invoke 아래의 스택");
        Path d = W.resolve("rf");
        Files.createDirectories(d);
        Files.writeString(d.resolve("RF.java"), """
                public class RF {
                    public static void hi() {
                        StackTraceElement[] st = new Throwable().getStackTrace();
                        StringBuilder sb = new StringBuilder();
                        for (int i = 1; i < st.length && !st[i].getMethodName().equals("main"); i++) sb.append(st[i].getClassName().replace("jdk.internal.reflect.", "")).append('.').append(st[i].getMethodName()).append(" <- ");
                        System.out.print(sb.append("main"));
                    }
                    public static void main(String[] a) throws Exception { RF.class.getMethod("hi").invoke(null); }
                }
                """);
        compile(d.resolve("o"), "--release", "17", d.resolve("RF.java").toString());
        String[][] cases = {{"JDK 21 기본", J21}, {"JDK 21 -Djdk.reflect.useDirectMethodHandle=false", J21, "-Djdk.reflect.useDirectMethodHandle=false"},
                {"JDK 25 기본", JAVA}, {"JDK 25 -Djdk.reflect.useDirectMethodHandle=false", JAVA, "-Djdk.reflect.useDirectMethodHandle=false"}};
        for (String[] c : cases) {
            if (!Files.exists(Path.of(c[1]))) continue;
            List<String> cmd = new ArrayList<>(List.of(c[1]));
            for (int k = 2; k < c.length; k++) cmd.add(c[k]);
            cmd.addAll(List.of("-cp", d.resolve("o").toString(), "RF"));
            System.out.println("  " + c[0] + " → " + run(cmd).text());
        }
        System.out.println();
    }

    // ---------- ⑦ 주소 해석 SPI ----------

    static void resolver() throws Exception {
        System.out.println("⑦ 인터넷 주소 해석 SPI(18, JEP 418) — 테스트에서 이름 풀이를 바꿔 끼우기");
        Path d = W.resolve("res");
        Files.createDirectories(d.resolve("src/lab"));
        Files.writeString(d.resolve("src/lab/LabResolverProvider.java"), """
                package lab;
                import java.net.*;
                import java.net.spi.*;
                import java.util.stream.Stream;
                public class LabResolverProvider extends InetAddressResolverProvider {
                    @Override public InetAddressResolver get(Configuration cfg) {
                        InetAddressResolver builtin = cfg.builtinResolver();
                        return new InetAddressResolver() {
                            @Override public Stream<InetAddress> lookupByName(String host, LookupPolicy p) throws UnknownHostException {
                                if (host.endsWith(".lab.test")) return Stream.of(InetAddress.getByAddress(host, new byte[] {127, 0, 0, 42}));
                                return builtin.lookupByName(host, p);
                            }
                            @Override public String lookupByAddress(byte[] addr) throws UnknownHostException { return builtin.lookupByAddress(addr); }
                        };
                    }
                    @Override public String name() { return "lab-resolver"; }
                }
                """);
        Files.writeString(d.resolve("src/lab/Lookup.java"), """
                package lab;
                public class Lookup {
                    public static void main(String[] a) {
                        for (String h : new String[] {"shop.lab.test", "localhost"}) {
                            try { System.out.print(h + "=" + java.net.InetAddress.getByName(h).getHostAddress() + "  "); }
                            catch (Exception e) { System.out.print(h + "=" + e.getClass().getSimpleName() + "  "); }
                        }
                    }
                }
                """);
        Path with = d.resolve("with");
        Path without = d.resolve("without");
        compile(with, d.resolve("src/lab/LabResolverProvider.java").toString(), d.resolve("src/lab/Lookup.java").toString());
        compile(without, d.resolve("src/lab/Lookup.java").toString());
        Files.createDirectories(with.resolve("META-INF/services"));
        Files.writeString(with.resolve("META-INF/services/java.net.spi.InetAddressResolverProvider"), "lab.LabResolverProvider\n");
        System.out.println("  제공자 없음 → " + run(JAVA, "-cp", without.toString(), "lab.Lookup").text());
        System.out.println("  제공자 있음 → " + run(JAVA, "-cp", with.toString(), "lab.Lookup").text());
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
