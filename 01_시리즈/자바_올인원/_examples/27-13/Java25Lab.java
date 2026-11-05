import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;
import javax.crypto.KDF;
import javax.crypto.SecretKey;
import javax.crypto.spec.HKDFParameterSpec;
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

/**
 * 27-13 Java 25 — ① javac --release 24·25, ② 간결한 소스 파일과 인스턴스 main(JDK 21 vs 25), ③ 유연한 생성자 본문(super() 앞에서 필드 초기화),
 * ④ Scoped Values vs ThreadLocal, ⑤ Compact Object Headers(객체 크기)와 세대별 Shenandoah, ⑥ AOT 캐시 한 번에 만들기·메서드 프로파일,
 * ⑦ JFR 메서드 타이밍, ⑧ KDF. 파일은 work/에만 두고 지워요.
 */
public class Java25Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            compactSource();
            flexibleConstructors();
            scopedValues();
            objectHeaders();
            aotCache();
            jfrMethodTiming();
            kdf();
        } finally {
            clean();
        }
    }

    // ---------- ① --release 24 · 25 ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("ScopedValue.newInstance()", "class A { Object f() { return ScopedValue.newInstance(); } }");
        SNIPPETS.put("import module java.base;", "import module java.base; class A { List<String> f() { return List.of(); } }");
        SNIPPETS.put("void main() { IO.println(…); } (간결한 소스)", "void main() { IO.println(\"hi\"); }");
        SNIPPETS.put("생성자에서 super() 앞에 필드 대입", "class A { final int x; A(int v) { x = Math.max(v, 0); super(); } }");
        SNIPPETS.put("KDF.getInstance(\"HKDF-SHA256\")", "class A { Object f() throws Exception { return javax.crypto.KDF.getInstance(\"HKDF-SHA256\"); } }");
        SNIPPETS.put("PEMEncoder (25 미리보기)", "class A { Object f() { return java.security.PEMEncoder.of(); } }");
        SNIPPETS.put("StableValue (25 미리보기 → 26 LazyConstant)", "class A { Object f() { return StableValue.of(); } }");
        SNIPPETS.put("case int x (기본형 패턴, 25 미리보기)", "class A { String f(int i) { return switch (i) { case int x when x > 0 -> \"p\"; case int x -> \"n\"; }; } }");
        SNIPPETS.put("StructuredTaskScope (25 미리보기)", "class A { Object f() throws Exception { return java.util.concurrent.StructuredTaskScope.open(); } }");
    }

    static int seq;

    static String javac(String src, String rel) throws IOException {
        Path dir = W.resolve("p" + (seq++));
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("A.java"), src);
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err),
                "--release", rel, "-Xlint:-options", "-d", dir.toString(), dir.resolve("A.java").toString());
        return rc == 0 ? "O" : "X";
    }

    static void probe() throws IOException {
        System.out.println("① javac --release 24 · 25 (미리보기는 X)");
        for (var e : SNIPPETS.entrySet()) System.out.printf("  %-46s 24:%s  25:%s%n", e.getKey(), javac(e.getValue(), "24"), javac(e.getValue(), "25"));
        System.out.println();
    }

    // ---------- 자식 ----------

    record Out(String text, int rc, long ms) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        long t = System.nanoTime();
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int rc = p.waitFor();
        return new Out(out.strip(), rc, (System.nanoTime() - t) / 1_000_000);
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    static String compile(Path out, String... args) {
        List<String> a = new ArrayList<>(List.of("-Xlint:-options", "-nowarn", "-d", out.toString()));
        a.addAll(List.of(args));
        StringWriter err = new StringWriter();
        int rc = ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(new StringWriter()), new PrintWriter(err), a.toArray(String[]::new));
        return rc == 0 ? "" : err.toString().lines().filter(l -> l.contains("error")).findFirst().orElse("오류");
    }

    // ---------- ② 간결한 소스 파일 ----------

    static void compactSource() throws Exception {
        System.out.println("② 간결한 소스 파일·인스턴스 main(21~24 미리보기 → 25 정식, JEP 512) — 클래스 선언 없이 시작하기");
        Path d = W.resolve("compact");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Hello.java"), """
                String greet(String name) { return "hello, " + name; }

                void main() {
                    var names = List.of("kim", "lee");
                    IO.println(names.stream().map(this::greet).toList());
                    IO.println("class=" + getClass().getName() + " final=" + java.lang.reflect.Modifier.isFinal(getClass().getModifiers()));
                }
                """);
        if (Files.exists(Path.of(J21))) System.out.println("  JDK 21 java Hello.java → " + run(J21, d.resolve("Hello.java").toString()).text().lines().findFirst().orElse("").replace(d.toString() + "/", ""));
        System.out.println("  JDK 25 java Hello.java → " + run(JAVA, d.resolve("Hello.java").toString()).text().replace("\n", " | "));
        System.out.println("    (import 없이 List를 썼어요: 간결한 소스 파일은 java.base 모듈 전체를 자동으로 import해요)");
        System.out.println();
    }

    // ---------- ③ 유연한 생성자 본문 ----------

    static void flexibleConstructors() throws Exception {
        System.out.println("③ 유연한 생성자 본문(22~24 미리보기 → 25 정식, JEP 513) — 부모 생성자가 재정의된 메서드를 부를 때");
        Path d = W.resolve("ctor");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Ctor.java"), """
                class Base {
                    Base() { System.out.print("부모 생성자가 본 값 → " + describe() + "  "); }
                    String describe() { return "base"; }
                }
                class OldStyle extends Base {
                    private final int size;
                    OldStyle(int s) { super(); size = s; }
                    @Override String describe() { return "OldStyle size=" + size; }
                }
                class NewStyle extends Base {
                    private final int size;
                    NewStyle(int s) {
                        if (s < 0) throw new IllegalArgumentException("음수 크기 " + s);
                        size = s;
                        super();
                    }
                    @Override String describe() { return "NewStyle size=" + size; }
                }
                public class Ctor {
                    public static void main(String[] a) {
                        new OldStyle(5);
                        System.out.println();
                        new NewStyle(5);
                        System.out.println();
                        try { new NewStyle(-1); } catch (IllegalArgumentException e) { System.out.println("검증이 super() 앞에서 → " + e.getMessage() + " (부모 생성자는 실행되지 않음)"); }
                    }
                }
                """);
        String r = compile(d.resolve("o24"), "--release", "24", d.resolve("Ctor.java").toString());
        System.out.println("  --release 24 컴파일 → " + (r.isEmpty() ? "성공" : r.replace(d.resolve("Ctor.java").toString(), "Ctor.java")));
        compile(d.resolve("o25"), "--release", "25", d.resolve("Ctor.java").toString());
        run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", d.resolve("o25").toString(), "Ctor").text().lines().forEach(l -> System.out.println("  " + l.strip()));
        System.out.println();
    }

    // ---------- ④ Scoped Values ----------

    static final ScopedValue<String> USER = ScopedValue.newInstance();
    static final ThreadLocal<String> TL = new ThreadLocal<>();
    static final InheritableThreadLocal<String> ITL = new InheritableThreadLocal<>();

    static void scopedValues() throws Exception {
        System.out.println("④ Scoped Values(20 인큐베이터 → 21~24 미리보기 → 25 정식, JEP 506)");
        List<String> log = new ArrayList<>();
        ScopedValue.where(USER, "kim").run(() -> {
            log.add("안=" + USER.get());
            ScopedValue.where(USER, "lee").run(() -> log.add("겹친 안=" + USER.get()));
            log.add("다시 바깥=" + USER.get());
        });
        String after;
        try { USER.get(); after = "읽힘"; } catch (java.util.NoSuchElementException e) { after = "NoSuchElementException"; }
        log.add("범위 밖 get() → " + after + ", orElse → " + USER.orElse("guest"));
        System.out.println("  " + log);
        String[] child = new String[3];
        TL.set("tl-kim");
        ITL.set("itl-kim");
        ScopedValue.where(USER, "sv-kim").run(() -> {
            Thread t = Thread.ofVirtual().start(() -> {
                child[0] = String.valueOf(TL.get());
                child[1] = String.valueOf(ITL.get());
                child[2] = USER.isBound() ? USER.get() : "(묶이지 않음)";
            });
            try { t.join(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });
        TL.remove();
        ITL.remove();
        System.out.println("  새로 만든 자식 스레드에서: ThreadLocal " + child[0] + " | InheritableThreadLocal " + child[1] + "(복사됨) | ScopedValue " + child[2]
                + " (자식에게 물려주려면 구조적 동시성의 StructuredTaskScope를 써요, 25에선 미리보기)");
        for (int round = 0; round < 3; round++) {
            long n = 20_000_000;
            long t = System.nanoTime();
            long[] acc = {0};
            ScopedValue.where(USER, "kim").run(() -> { for (long i = 0; i < n; i++) acc[0] += USER.get().length(); });
            double sv = (System.nanoTime() - t) / (double) n;
            TL.set("kim");
            t = System.nanoTime();
            for (long i = 0; i < n; i++) acc[0] += TL.get().length();
            double tl = (System.nanoTime() - t) / (double) n;
            TL.remove();
            System.out.printf("  %d회 읽기 비용: ScopedValue.get() %.2fns | ThreadLocal.get() %.2fns (합 %d)%n", round + 1, sv, tl, acc[0] % 10);
        }
        System.out.println();
    }

    // ---------- ⑤ Compact Object Headers ----------

    static void objectHeaders() throws Exception {
        System.out.println("⑤ Compact Object Headers(24 실험 → 25 정식, JEP 519)와 세대별 Shenandoah(24 실험 → 25 정식, JEP 521)");
        Path d = W.resolve("hdr");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Size.java"), """
                public class Size {
                    record P(int x, int y) { }
                    static Object[] keep;
                    public static void main(String[] a) {
                        int n = 3_000_000;
                        System.gc();
                        long before = used();
                        keep = new Object[n];
                        long arr = used() - before;
                        for (int i = 0; i < n; i++) keep[i] = a[0].equals("Object") ? new Object() : new P(i, i);
                        System.gc();
                        System.out.printf("%.1f", (used() - before - arr) / (double) n);
                    }
                    static long used() { Runtime r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory(); }
                }
                """);
        compile(d, "--release", "21", d.resolve("Size.java").toString());
        for (String kind : List.of("Object", "record P(int x, int y)")) {
            String arg = kind.equals("Object") ? "Object" : "P";
            String def = run(JAVA, "-Xmx1g", "-cp", d.toString(), "Size", arg).text();
            String compact = run(JAVA, "-Xmx1g", "-XX:+UseCompactObjectHeaders", "-cp", d.toString(), "Size", arg).text();
            String j21 = Files.exists(Path.of(J21)) ? run(J21, "-Xmx1g", "-cp", d.toString(), "Size", arg).text() : "?";
            System.out.println("  new " + kind + " 300만 개, 객체 하나의 힙 크기: JDK 25 기본 " + def + "바이트 | -XX:+UseCompactObjectHeaders " + compact + "바이트 | JDK 21 " + j21 + "바이트");
        }
        if (Files.exists(Path.of(J21))) {
            Out o = run(J21, "-XX:+UseCompactObjectHeaders", "-version");
            System.out.println("  JDK 21 -XX:+UseCompactObjectHeaders → " + o.text().lines().findFirst().orElse(""));
        }
        Files.writeString(d.resolve("Names.java"), """
                public class Names {
                    public static void main(String[] a) {
                        var n = new java.util.ArrayList<String>();
                        for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) n.add(b.getName());
                        System.out.print(n);
                    }
                }
                """);
        compile(d, d.resolve("Names.java").toString());
        Out gen = run(JAVA, "-XX:+UseShenandoahGC", "-XX:ShenandoahGCMode=generational", "-cp", d.toString(), "Names");
        System.out.println("  JDK 25 -XX:+UseShenandoahGC -XX:ShenandoahGCMode=generational(잠금 해제 없이) → 종료 코드 " + gen.rc() + ", " + gen.text());
        System.out.println();
    }

    // ---------- ⑥ AOT 캐시 ----------

    static void aotCache() throws Exception {
        System.out.println("⑥ AOT 캐시(24 JEP 483 → 25 한 번에 만들기 JEP 514 + 메서드 프로파일 JEP 515)");
        Path d = W.resolve("aot");
        Files.createDirectories(d.resolve("src"));
        Files.writeString(d.resolve("src/App.java"), """
                import java.util.*;
                import java.util.stream.*;
                import java.time.*;
                import java.util.regex.*;
                public class App {
                    public static void main(String[] a) {
                        long t0 = System.nanoTime();
                        var p = Pattern.compile("(\\\\w+)@(\\\\w+)\\\\.com");
                        var list = IntStream.range(0, 20000).mapToObj(i -> "user" + i + "@shop.com").collect(Collectors.toList());
                        long hits = list.stream().filter(s -> p.matcher(s).matches()).count();
                        var m = new TreeMap<String, Integer>();
                        for (String s : list) m.merge(s.substring(0, 5), 1, Integer::sum);
                        var d = LocalDate.of(2026, 10, 30).plusDays(hits % 7);
                        var json = list.stream().limit(100).map(s -> "\\"" + s + "\\"").collect(Collectors.joining(",", "[", "]"));
                        System.out.print("work=" + (System.nanoTime() - t0) / 1_000_000 + "ms hits=" + hits + " keys=" + m.size() + " " + d + " " + json.length());
                    }
                }
                """);
        Path cls = d.resolve("cls");
        compile(cls, d.resolve("src/App.java").toString());
        Path jar = d.resolve("app.jar");
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", jar.toString(), "-C", cls.toString(), ".");
        Path aot = d.resolve("app.aot");
        Out train = run(JAVA, "-XX:AOTCacheOutput=" + aot, "-cp", jar.toString(), "App");
        System.out.println("  만들기: java -XX:AOTCacheOutput=app.aot -cp app.jar App → " + train.text().lines().filter(l -> l.contains("AOTCache creation")).findFirst().orElse("?").replaceAll(".*complete: ", "완료 ")
                .replace(aot.toString(), "app.aot") + ", 훈련 실행 " + train.ms() + "ms");
        List<Long> plainT = new ArrayList<>(), aotT = new ArrayList<>(), plainW = new ArrayList<>(), aotW = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            Out p = run(JAVA, "-cp", jar.toString(), "App");
            Out q = run(JAVA, "-XX:AOTCache=" + aot, "-cp", jar.toString(), "App");
            plainT.add(p.ms());
            aotT.add(q.ms());
            plainW.add(Long.parseLong(p.text().replaceAll(".*work=(\\d+)ms.*", "$1")));
            aotW.add(Long.parseLong(q.text().replaceAll(".*work=(\\d+)ms.*", "$1")));
        }
        System.out.println("  실행 3번: 기본 전체 " + range(plainT) + "(그중 일 " + range(plainW) + ") | AOT 캐시 전체 " + range(aotT) + "(그중 일 " + range(aotW) + ")");
        Path dirCp = d.resolve("dircp.aot");
        Out dirTry = run(JAVA, "-XX:AOTCacheOutput=" + dirCp, "-cp", cls.toString(), "App");
        String dt = dirTry.text();
        int at = dt.indexOf("Error:");
        System.out.println("  클래스 경로가 폴더(jar 아님)면 → 앱은 실행, 캐시 파일 생김? " + Files.exists(dirCp) + " | " + (at >= 0 ? dt.substring(at).lines().findFirst().orElse("") : "(오류 없음)"));
        Files.deleteIfExists(aot);
        Files.deleteIfExists(dirCp);
        System.out.println();
    }

    static String range(List<Long> v) {
        return v.stream().min(Long::compare).orElseThrow() + "~" + v.stream().max(Long::compare).orElseThrow() + "ms";
    }

    // ---------- ⑦ JFR 메서드 타이밍 ----------

    static void jfrMethodTiming() throws Exception {
        System.out.println("⑦ JFR 메서드 타이밍·추적(25, JEP 520) — 코드 수정 없이 특정 메서드의 호출 수·시간");
        Path d = W.resolve("aot");
        Path rec = d.resolve("mt.jfr");
        Out o = run(JAVA, "-XX:StartFlightRecording:method-timing=java.util.TreeMap::merge,filename=" + rec, "-cp", d.resolve("app.jar").toString(), "App");
        if (!Files.exists(rec)) { System.out.println("  기록 실패: " + o.text()); return; }
        for (RecordedEvent e : RecordingFile.readAllEvents(rec)) {
            if (e.getEventType().getName().equals("jdk.MethodTiming")) {
                jdk.jfr.consumer.RecordedMethod m = e.getValue("method");
                System.out.printf("  jdk.MethodTiming → %s.%s 호출 %d번, 평균 %.4fms, 최대 %.3fms (기록 파일 %dKB)%n", m.getType().getName(), m.getName(),
                        e.getLong("invocations"), e.getDuration("average").toNanos() / 1e6, e.getDuration("maximum").toNanos() / 1e6, Files.size(rec) / 1024);
                break;
            }
        }
        Files.deleteIfExists(rec);
        System.out.println();
    }

    // ---------- ⑧ KDF ----------

    static void kdf() throws Exception {
        System.out.println("⑧ 키 유도 함수 KDF API(24 미리보기 → 25 정식, JEP 510) — 하나의 비밀에서 용도별 키를 뽑기");
        byte[] ikm = HexFormat.of().parseHex("0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b0b");
        byte[] salt = HexFormat.of().parseHex("000102030405060708090a0b0c");
        KDF hkdf = KDF.getInstance("HKDF-SHA256");
        SecretKey enc = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand("enc".getBytes(StandardCharsets.UTF_8), 32));
        SecretKey mac = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand("mac".getBytes(StandardCharsets.UTF_8), 32));
        SecretKey enc2 = hkdf.deriveKey("AES", HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt).thenExpand("enc".getBytes(StandardCharsets.UTF_8), 32));
        byte[] rfc = hkdf.deriveData(HKDFParameterSpec.ofExtract().addIKM(ikm).addSalt(salt)
                .thenExpand(HexFormat.of().parseHex("f0f1f2f3f4f5f6f7f8f9"), 42));
        System.out.println("  같은 비밀·같은 용도(\"enc\") → 같은 키? " + java.util.Arrays.equals(enc.getEncoded(), enc2.getEncoded())
                + " | 용도만 다르게(\"mac\") → 같은 키? " + java.util.Arrays.equals(enc.getEncoded(), mac.getEncoded()) + " | 키 길이 " + enc.getEncoded().length + "바이트");
        System.out.println("  RFC 5869 시험 벡터 1의 결과 앞 8바이트 " + HexFormat.of().formatHex(rfc, 0, 8) + " (표준 문서의 값 3cb25f25faacd57a와 비교)");
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
