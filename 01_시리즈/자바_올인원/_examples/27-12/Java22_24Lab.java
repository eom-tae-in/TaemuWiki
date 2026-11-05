import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.constant.ClassDesc;
import java.lang.constant.ConstantDescs;
import java.lang.constant.MethodTypeDesc;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.spi.ToolProvider;
import java.util.stream.Gatherer;
import java.util.stream.Gatherers;
import java.util.stream.Stream;
import javax.crypto.KEM;

/**
 * 27-12 Java 22~24 — ① javac --release 21~25, ② FFM(22 정식)과 네이티브 접근 경고, ③ 여러 소스 파일 실행(22), ④ Markdown 문서 주석(23),
 * ⑤ Stream Gatherers(24), ⑥ Class-File API(24), ⑦ 양자내성 암호 ML-KEM·ML-DSA(24)의 크기와 시간. 파일은 work/에만 두고 지워요.
 */
public class Java22_24Lab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final String J21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/java";
    static final String JAVADOC21 = "/usr/lib/jvm/java-21-openjdk-amd64/bin/javadoc";

    public static void main(String[] args) throws Throwable {
        clean();
        Files.createDirectories(W);
        try {
            probe();
            ffm();
            multiFile();
            markdownDocs();
            gatherers();
            classFileApi();
            pqc();
        } finally {
            clean();
        }
    }

    // ---------- ① --release ----------

    static final Map<String, String> SNIPPETS = new LinkedHashMap<>();
    static {
        SNIPPETS.put("Arena.ofConfined() (FFM)", "class A { Object f() { return java.lang.foreign.Arena.ofConfined(); } }");
        SNIPPETS.put("for (var _ : list) (이름 없는 변수)", "class A { int f(java.util.List<String> l) { int n = 0; for (var _ : l) n++; return n; } }");
        SNIPPETS.put("stream.gather(Gatherers.windowFixed(2))", "class A { Object f() { return java.util.stream.Stream.of(1, 2).gather(java.util.stream.Gatherers.windowFixed(2)).toList(); } }");
        SNIPPETS.put("ClassFile.of() (Class-File API)", "class A { Object f() { return java.lang.classfile.ClassFile.of(); } }");
        SNIPPETS.put("javax.crypto.KDF (24 미리보기 → 25)", "class A { Object f() throws Exception { return javax.crypto.KDF.getInstance(\"HKDF-SHA256\"); } }");
        SNIPPETS.put("생성자에서 super() 앞에 문장", "class A extends Object { final int x; A(int v) { if (v < 0) throw new IllegalArgumentException(); x = v; super(); } }");
        SNIPPETS.put("import module java.base;", "import module java.base; class A { List<String> f() { return List.of(); } }");
        SNIPPETS.put("switch (i) { case int x when … } (기본형 패턴)", "class A { String f(int i) { return switch (i) { case 0 -> \"z\"; case int x when x > 0 -> \"p\"; case int x -> \"n\"; }; } }");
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
        System.out.println("① javac --release 21 ~ 25 (JDK 25의 javac, 미리보기는 X)");
        System.out.printf("  %-44s %s%n", "", "21 22 23 24 25");
        for (var e : SNIPPETS.entrySet()) {
            StringBuilder row = new StringBuilder();
            for (int rel = 21; rel <= 25; rel++) row.append(javac(e.getValue(), String.valueOf(rel))).append("  ");
            System.out.printf("  %-44s %s%n", e.getKey(), row.toString().strip());
        }
        System.out.println();
    }

    // ---------- 자식 ----------

    record Out(String text, int rc) { }

    static Out run(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Out(out.strip(), p.waitFor());
    }

    static Out run(String... cmd) throws Exception { return run(List.of(cmd)); }

    // ---------- ② FFM ----------

    static void ffm() throws Exception {
        System.out.println("② FFM API(14~21 인큐베이터·미리보기 → 22 정식, JEP 454) — C 표준 라이브러리 strlen·qsort 부르기");
        Path d = W.resolve("ffm");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Ffm.java"), """
                import java.lang.foreign.*;
                import java.lang.invoke.*;
                public class Ffm {
                    static int cmp(MemorySegment a, MemorySegment b) {
                        return Integer.compare(a.get(ValueLayout.JAVA_INT, 0), b.get(ValueLayout.JAVA_INT, 0));
                    }
                    public static void main(String[] args) throws Throwable {
                        Linker linker = Linker.nativeLinker();
                        SymbolLookup std = linker.defaultLookup();
                        MethodHandle strlen = linker.downcallHandle(std.find("strlen").orElseThrow(),
                                FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
                        MethodHandle qsort = linker.downcallHandle(std.find("qsort").orElseThrow(),
                                FunctionDescriptor.ofVoid(ValueLayout.ADDRESS, ValueLayout.JAVA_LONG, ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));
                        MethodHandle cmp = MethodHandles.lookup().findStatic(Ffm.class, "cmp",
                                MethodType.methodType(int.class, MemorySegment.class, MemorySegment.class));
                        MemorySegment leaked;
                        try (Arena arena = Arena.ofConfined()) {
                            MemorySegment s = arena.allocateFrom("\\uC548\\uB155 FFM");
                            long n = (long) strlen.invokeExact(s);
                            MemorySegment arr = arena.allocateFrom(ValueLayout.JAVA_INT, 5, 3, 9, 1, 7);
                            MemorySegment fn = linker.upcallStub(cmp, FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS.withTargetLayout(ValueLayout.JAVA_INT), ValueLayout.ADDRESS.withTargetLayout(ValueLayout.JAVA_INT)), arena);
                            qsort.invokeExact(arr, 5L, 4L, fn);
                            System.out.println("strlen(\\"\\uC548\\uB155 FFM\\") = " + n + " (UTF-8 바이트) | qsort + 자바 비교 함수 콜백 → " + java.util.Arrays.toString(arr.toArray(ValueLayout.JAVA_INT)));
                            String oob;
                            try { arr.get(ValueLayout.JAVA_INT, 20); oob = "읽힘"; } catch (IndexOutOfBoundsException e) { oob = "IndexOutOfBoundsException"; }
                            System.out.println("세그먼트 범위 밖 읽기 → " + oob);
                            leaked = arr;
                        }
                        String closed;
                        try { leaked.get(ValueLayout.JAVA_INT, 0); closed = "읽힘"; } catch (IllegalStateException e) { closed = "IllegalStateException(" + e.getMessage() + ")"; }
                        System.out.println("Arena를 닫은 뒤 읽기 → " + closed);
                    }
                }
                """);
        for (String flag : List.of("", "--enable-native-access=ALL-UNNAMED")) {
            List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
            if (!flag.isEmpty()) cmd.add(flag);
            cmd.add(d.resolve("Ffm.java").toString());
            List<String> ls = run(cmd).text().lines().toList();
            long warn = ls.stream().filter(l -> l.startsWith("WARNING")).count();
            System.out.println("  JDK 25 " + (flag.isEmpty() ? "옵션 없음" : flag) + " → WARNING " + warn + "줄"
                    + (warn > 0 ? " (\"" + ls.stream().filter(l -> l.startsWith("WARNING")).findFirst().orElse("").substring(9) + "\")" : ""));
            if (flag.isEmpty()) ls.stream().filter(l -> !l.startsWith("WARNING") && !l.isBlank()).forEach(l -> System.out.println("    " + l));
        }
        System.out.println();
    }

    // ---------- ③ 여러 소스 파일 ----------

    static void multiFile() throws Exception {
        System.out.println("③ 여러 소스 파일 실행(22, JEP 458) — Main.java가 같은 폴더의 Helper.java를 쓸 때");
        Path d = W.resolve("multi");
        Files.createDirectories(d);
        Files.writeString(d.resolve("Main.java"), "public class Main { public static void main(String[] a) { System.out.print(Helper.greet(\"multi\")); } }");
        Files.writeString(d.resolve("Helper.java"), "class Helper { static String greet(String s) { return \"hello \" + s; } }");
        if (Files.exists(Path.of(J21))) System.out.println("  JDK 21 java Main.java → " + run(J21, d.resolve("Main.java").toString()).text().lines().findFirst().orElse("").replace(d.toString() + "/", ""));
        System.out.println("  JDK 25 java Main.java → " + run(JAVA, d.resolve("Main.java").toString()).text());
        System.out.println();
    }

    // ---------- ④ Markdown 문서 주석 ----------

    static void markdownDocs() throws Exception {
        System.out.println("④ Markdown 문서 주석(23, JEP 467) — /// 로 쓴 주석을 javadoc이 어떻게 읽나");
        Path src = W.resolve("md/src/shop");
        Files.createDirectories(src);
        Files.writeString(src.resolve("Price.java"), """
                package shop;

                /// 가격 계산기.
                ///
                /// - **할인**을 먼저 적용하고
                /// - 그다음 `tax`를 더해요.
                ///
                /// 결과는 [Math#round(double)]으로 반올림해요.
                public class Price {
                    /// 최종 가격을 돌려줘요.
                    /// @param base 기본 가격
                    /// @return 최종 가격
                    public long total(double base) { return Math.round(base * 1.1); }
                }
                """);
        String[][] tools = {{"JDK 21 javadoc", JAVADOC21}, {"JDK 25 javadoc", Path.of(JAVA).getParent().resolve("javadoc").toString()}};
        int k = 0;
        for (String[] t : tools) {
            if (!Files.exists(Path.of(t[1]))) continue;
            Path out = W.resolve("md/out" + (k++));
            Out o = run(t[1], "-quiet", "-J-Dstdout.encoding=UTF-8", "-encoding", "UTF-8", "-d", out.toString(), "--source-path", W.resolve("md/src").toString(), "shop");
            Path html = out.resolve("shop/Price.html");
            if (!Files.exists(html)) { System.out.println("  " + t[1] + " → 실패 " + o.text()); continue; }
            String h = Files.readString(html);
            boolean desc = h.contains("가격 계산기");
            boolean strong = h.contains("<strong>할인</strong>");
            boolean list = h.contains("먼저 적용하고</li>");
            boolean code = h.contains("<code>tax</code>");
            boolean link = h.contains("Math.html#round(double)");
            long warns = o.text().lines().filter(l -> l.contains("warning")).count();
            System.out.println("  " + t[0] + " → 클래스 설명 있음 " + desc + ", 굵게 " + strong + ", 목록 " + list + ", 코드 " + code + ", Math.round 링크 " + link + ", 경고 " + warns + "줄");
        }
        System.out.println();
    }

    // ---------- ⑤ Stream Gatherers ----------

    static void gatherers() {
        System.out.println("⑤ Stream Gatherers(22·23 미리보기 → 24 정식, JEP 485) — 중간 연산을 직접 만들기");
        System.out.println("  windowFixed(3) " + Stream.of(1, 2, 3, 4, 5, 6, 7).gather(Gatherers.windowFixed(3)).toList()
                + " | windowSliding(3) " + Stream.of(1, 2, 3, 4, 5).gather(Gatherers.windowSliding(3)).toList());
        System.out.println("  scan(합) " + Stream.of(1, 2, 3, 4).gather(Gatherers.scan(() -> 0, Integer::sum)).toList()
                + " | fold(이어 붙이기) " + Stream.of(1, 2, 3, 4).gather(Gatherers.fold(() -> "", (a, x) -> a + x)).toList());
        Gatherer<String, ?, String> distinctByLength = Gatherer.ofSequential(
                () -> new java.util.HashSet<Integer>(),
                Gatherer.Integrator.ofGreedy((seen, s, down) -> !seen.add(s.length()) || down.push(s)));
        System.out.println("  직접 만든 '길이가 처음 나온 것만' " + Stream.of("a", "bb", "c", "ddd", "ee", "f").gather(distinctByLength).toList());
        Gatherer<Integer, ?, Integer> takeUntilSum = Gatherer.ofSequential(
                () -> new int[1],
                (sum, x, down) -> { sum[0] += x; return down.push(x) && sum[0] < 10; });
        System.out.println("  직접 만든 '합이 10이 될 때까지' " + Stream.iterate(1, x -> x + 1).gather(takeUntilSum).toList() + " (무한 스트림도 멈춰요)");
        for (int round = 0; round < 3; round++) {
            long t = System.nanoTime();
            List<String> out = Stream.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 10)
                    .gather(Gatherers.mapConcurrent(5, x -> { sleep(100); return x + (Thread.currentThread().isVirtual() ? "v" : "p"); }))
                    .toList();
            System.out.printf("  mapConcurrent(5) — 100ms 걸리는 일 10개: %dms, 결과 순서 유지 %s%n", (System.nanoTime() - t) / 1_000_000, out);
        }
        System.out.println();
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    // ---------- ⑥ Class-File API ----------

    static void classFileApi() throws Throwable {
        System.out.println("⑥ Class-File API(22·23 미리보기 → 24 정식, JEP 484) — JDK 안의 바이트코드 도구");
        byte[] bytes;
        try (InputStream in = Object.class.getResourceAsStream("/java/util/ArrayList.class")) { bytes = in.readAllBytes(); }
        ClassModel cm = ClassFile.of().parse(bytes);
        long privateMethods = cm.methods().stream().filter(m -> (m.flags().flagsMask() & ClassFile.ACC_PRIVATE) != 0).count();
        System.out.println("  ArrayList.class 읽기: 버전 " + cm.majorVersion() + "." + cm.minorVersion() + ", 메서드 " + cm.methods().size() + "개(private " + privateMethods
                + "), 필드 " + cm.fields().size() + "개, 이 JDK가 아는 최신 버전 " + ClassFile.latestMajorVersion());
        byte[] gen = ClassFile.of().build(ClassDesc.of("Gen42"), cb -> cb
                .withMethod("answer", MethodTypeDesc.of(ConstantDescs.CD_int), ClassFile.ACC_PUBLIC | ClassFile.ACC_STATIC,
                        mb -> mb.withCode(code -> code.bipush(42).ireturn())));
        var hidden = MethodHandles.lookup().defineHiddenClass(gen, true);
        int answer = (int) hidden.findStatic(hidden.lookupClass(), "answer", MethodType.methodType(int.class)).invokeExact();
        System.out.println("  만들기: 메서드 하나짜리 클래스 " + gen.length + "바이트 생성 → 숨은 클래스로 정의 → answer() = " + answer + ", 클래스 이름 " + hidden.lookupClass().getName().replaceAll("/0x[0-9a-f]+", "/0x…"));
        byte[] stripped = ClassFile.of().transformClass(cm, (b, e) -> {
            if (e instanceof java.lang.classfile.MethodModel m && m.methodName().stringValue().equals("trimToSize")) return;
            b.with(e);
        });
        System.out.println("  바꾸기: ArrayList에서 trimToSize 메서드를 뺀 사본 " + bytes.length + " → " + stripped.length + "바이트, 메서드 " + ClassFile.of().parse(stripped).methods().size() + "개");
        System.out.println();
    }

    // ---------- ⑦ 양자내성 암호 ----------

    static void pqc() throws Exception {
        System.out.println("⑦ 양자내성 암호(24, JEP 496·497) — ML-KEM·ML-DSA를 지금의 X25519·Ed25519·RSA와 크기·시간 비교(한 바퀴 데운 뒤 측정)");
        record Row(String name, int pub, int out, double ms) { }
        List<Row> rows = new ArrayList<>();
        for (String[] kem : new String[][] {{"X25519", "DHKEM"}, {"ML-KEM-768", "ML-KEM"}}) {
            KeyPair kp = KeyPairGenerator.getInstance(kem[0].startsWith("ML") ? "ML-KEM-768" : "X25519").generateKeyPair();
            KEM k = KEM.getInstance(kem[1]);
            KEM.Encapsulated enc = null;
            int n = 300;
            long t = 0;
            for (int warm = 0; warm < 2; warm++) {
                t = System.nanoTime();
                for (int i = 0; i < n; i++) enc = k.newEncapsulator(kp.getPublic()).encapsulate();
            }
            double ms = (System.nanoTime() - t) / 1e6 / n;
            byte[] back = k.newDecapsulator(kp.getPrivate()).decapsulate(enc.encapsulation()).getEncoded();
            if (!Arrays.equals(back, enc.key().getEncoded())) throw new IllegalStateException("불일치");
            rows.add(new Row("KEM " + kem[0], kp.getPublic().getEncoded().length, enc.encapsulation().length, ms));
        }
        for (String[] sig : new String[][] {{"Ed25519", "Ed25519", "Ed25519"}, {"RSA-2048", "RSA", "SHA256withRSA"}, {"ML-DSA-65", "ML-DSA-65", "ML-DSA"}}) {
            KeyPairGenerator g = KeyPairGenerator.getInstance(sig[1]);
            if (sig[1].equals("RSA")) g.initialize(2048);
            KeyPair kp = g.generateKeyPair();
            byte[] msg = "order#42 amount=1200".getBytes(StandardCharsets.UTF_8);
            Signature s = Signature.getInstance(sig[2]);
            byte[] signature = null;
            int n = 150;
            long t = 0;
            for (int warm = 0; warm < 2; warm++) {
                t = System.nanoTime();
                for (int i = 0; i < n; i++) { s.initSign(kp.getPrivate()); s.update(msg); signature = s.sign(); }
            }
            double ms = (System.nanoTime() - t) / 1e6 / n;
            Signature v = Signature.getInstance(sig[2]);
            v.initVerify(kp.getPublic());
            v.update(msg);
            if (!v.verify(signature)) throw new IllegalStateException("검증 실패");
            rows.add(new Row("서명 " + sig[0], kp.getPublic().getEncoded().length, signature.length, ms));
        }
        for (Row r : rows) System.out.printf("  %-18s 공개 키(인코딩) %5d바이트 | 캡슐·서명 %5d바이트 | 한 번 %.3fms%n", r.name(), r.pub(), r.out(), r.ms());
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
