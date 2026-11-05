import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.Attributes;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeModel;
import java.lang.classfile.MethodModel;
import java.lang.classfile.constantpool.PoolEntry;
import java.lang.classfile.constantpool.Utf8Entry;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 26-08 Android와 자바 — 안드로이드 도구는 실행할 수 없어서, 같은 문제를 JDK로 재 봐요.
 * ① API 수준: javac --release N으로 "이 버전에 없는 API"를 컴파일에서 잡기(안드로이드의 minSdk·API 레벨 검사와 같은 생각)
 * ② 언어 기능이 기대는 실행 시간 클래스: 람다·문자열 연결·record·패턴 switch가 만든 invokedynamic 부트스트랩(디슈가링 대상)
 * ③ DEX가 상수 풀을 합치는 이유: 클래스 파일 여러 개의 상수 풀 문자열 중복
 * ④ 스택 기반 바이트코드 vs 레지스터 기반 DEX: 명령 개수 비교(DEX는 설명용 손 번역)
 */
public class AndroidLab {
    static final Path W = Path.of("work");
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow();

    public static void main(String[] args) throws Exception {
        clean();
        Files.createDirectories(W);
        try {
            apiLevels();
            runtimeDependencies();
            constantPools();
            stackVsRegister();
        } finally {
            clean();
        }
    }

    // ---------- ① API 수준 ----------

    static final Map<String, String> APIS = new LinkedHashMap<>();
    static {
        APIS.put("Optional.of(1).isPresent()", "boolean r = java.util.Optional.of(1).isPresent();");
        APIS.put("List.of(1, 2)", "var r = java.util.List.of(1, 2);");
        APIS.put("\" \".isBlank()", "boolean r = \" \".isBlank();");
        APIS.put("Stream.of(1).toList()", "var r = java.util.stream.Stream.of(1).toList();");
        APIS.put("List.of(1).getFirst()", "var r = java.util.List.of(1).getFirst();");
        APIS.put("IO.println(\"hi\")", "IO.println(\"hi\");");
    }

    static void apiLevels() throws IOException {
        System.out.println("① javac --release N — 그 버전의 공개 API만 보고 컴파일해요(안드로이드 minSdk 검사와 같은 발상)");
        int[] releases = {8, 11, 17, 21, 25};
        StringBuilder head = new StringBuilder(String.format("  %-28s", "API"));
        for (int r : releases) head.append(String.format("%-9s", "--rel " + r));
        System.out.println(head);
        for (var e : APIS.entrySet()) {
            StringBuilder row = new StringBuilder(String.format("  %-28s", e.getKey()));
            for (int r : releases) {
                String body = r < 10 ? e.getValue().replace("var r", "Object r") : e.getValue();   // var는 JDK 10부터
                String src = "public class Api { void m() { " + body + " } }";
                Path dir = W.resolve("api-" + r + "-" + Math.abs(e.getKey().hashCode()));
                Files.createDirectories(dir);
                Files.writeString(dir.resolve("Api.java"), src);
                String err = javac("--release", String.valueOf(r), "-d", dir.toString(), dir.resolve("Api.java").toString());
                row.append(String.format("%-9s", err.isEmpty() ? "O" : "X"));
            }
            System.out.println(row);
        }
        System.out.println();
    }

    // ---------- ② 언어 기능이 기대는 실행 시간 클래스 ----------

    static final String SAMPLE = """
            import java.util.function.Supplier;
            public class Sample {
                record Point(int x, int y) { }
                sealed interface Shape permits Circle, Square { }
                record Circle(int r) implements Shape { }
                record Square(int s) implements Shape { }
                static Supplier<String> lambda() { return () -> "hi"; }
                static String concat(int n) { return "n=" + n; }
                static int area(Shape s) { return switch (s) { case Circle c -> 3 * c.r() * c.r(); case Square q -> q.s() * q.s(); }; }
            }
            """;

    static void runtimeDependencies() throws IOException {
        System.out.println("② 언어 기능 → 클래스 파일이 실행 중에 부르는 JDK 클래스(invokedynamic 부트스트랩) — 옛 안드로이드엔 없던 것들");
        for (String rel : List.of("17", "21")) {
            Path out = W.resolve("sample-" + rel);
            Path src = W.resolve("src-" + rel + "/Sample.java");
            Files.createDirectories(src.getParent());
            Files.writeString(src, SAMPLE);
            String err = javac("--release", rel, "-d", out.toString(), src.toString());
            if (!err.isEmpty()) {
                System.out.println("  --release " + rel + " → 컴파일 오류: " + err.lines().filter(l -> l.contains("error")).findFirst().orElse(err).replaceAll(".*error: ", ""));
                continue;
            }
            Map<String, Set<String>> byFeature = new LinkedHashMap<>();
            int major = 0;
            try (Stream<Path> s = Files.walk(out)) {
                for (Path p : s.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                    ClassModel cm = ClassFile.of().parse(Files.readAllBytes(p));
                    major = cm.majorVersion();
                    for (MethodModel m : cm.methods()) {
                        m.findAttribute(Attributes.code()).ifPresent(code -> {
                            for (var el : code) {
                                if (el instanceof InvokeDynamicInstruction indy) {
                                    String owner = indy.bootstrapMethod().owner().displayName();
                                    byFeature.computeIfAbsent(owner + "." + indy.bootstrapMethod().methodName(), k -> new TreeSet<>())
                                            .add(cm.thisClass().asInternalName() + "." + m.methodName().stringValue());
                                }
                            }
                        });
                    }
                }
            }
            System.out.println("  --release " + rel + " (클래스 파일 버전 " + major + "):");
            byFeature.forEach((bsm, users) -> System.out.println("    " + bsm + " ← " + users));
        }
        Path out8 = W.resolve("sample-8");
        Path src8 = W.resolve("src-8/Sample8.java");
        Files.createDirectories(src8.getParent());
        Files.writeString(src8, "public class Sample8 { static String concat(int n) { return \"n=\" + n; } static Runnable r() { return () -> { }; } }");
        javac("--release", "8", "-d", out8.toString(), src8.toString());
        ClassModel cm8 = ClassFile.of().parse(Files.readAllBytes(out8.resolve("Sample8.class")));
        List<String> concatCalls = new ArrayList<>();
        for (MethodModel m : cm8.methods()) {
            if (!m.methodName().equalsString("concat")) continue;
            CodeModel code = m.findAttribute(Attributes.code()).orElseThrow();
            for (var el : code) if (el instanceof java.lang.classfile.instruction.InvokeInstruction inv) concatCalls.add(inv.owner().asInternalName().replace("java/lang/", "") + "." + inv.name().stringValue());
        }
        System.out.println("  --release 8 (클래스 파일 버전 " + cm8.majorVersion() + "): 문자열 연결 → " + concatCalls + " | 람다는 여전히 LambdaMetafactory");
        System.out.println();
    }

    // ---------- ③ 상수 풀 중복: DEX는 앱 전체가 문자열·타입·메서드 표를 하나로 나눠 써요 ----------

    static void constantPools() throws IOException {
        System.out.println("③ 클래스 파일마다 따로 가진 상수 풀 — 같은 문자열이 얼마나 반복되나(JDK의 java.util 클래스로 측정)");
        try (var fs = java.nio.file.FileSystems.newFileSystem(java.net.URI.create("jrt:/"), Map.of())) {
            Path dir = fs.getPath("/modules/java.base/java/util");
            int files = 0;
            long total = 0, utf8 = 0, bytes = 0;
            Set<String> distinct = new HashSet<>();
            try (Stream<Path> s = Files.list(dir)) {
                for (Path p : s.filter(f -> f.toString().endsWith(".class")).sorted().toList()) {
                    byte[] b = Files.readAllBytes(p);
                    bytes += b.length;
                    files++;
                    ClassModel cm = ClassFile.of().parse(b);
                    for (PoolEntry e : cm.constantPool()) {
                        total++;
                        if (e instanceof Utf8Entry u) {
                            utf8++;
                            distinct.add(u.stringValue());
                        }
                    }
                }
            }
            System.out.printf("  클래스 파일 %d개, %d KB | 상수 풀 항목 %d개 중 UTF-8 문자열 %d개 → 서로 다른 문자열은 %d개(%.0f%%가 중복)%n",
                    files, bytes / 1024, total, utf8, distinct.size(), 100.0 * (utf8 - distinct.size()) / utf8);
        }
        System.out.println();
    }

    // ---------- ④ 스택 기반 vs 레지스터 기반 ----------

    static void stackVsRegister() throws IOException {
        System.out.println("④ int f(int a, int b, int c) { return a * b + c; } — JVM 바이트코드(스택 기반)");
        Path src = W.resolve("calc/Calc.java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, "public class Calc { static int f(int a, int b, int c) { return a * b + c; } }");
        javac("--release", "17", "-d", W.resolve("calc-out").toString(), src.toString());
        ClassModel cm = ClassFile.of().parse(Files.readAllBytes(W.resolve("calc-out/Calc.class")));
        MethodModel f = cm.methods().stream().filter(m -> m.methodName().equalsString("f")).findFirst().orElseThrow();
        List<String> ins = new ArrayList<>();
        f.findAttribute(Attributes.code()).orElseThrow().forEach(el -> {
            if (el instanceof java.lang.classfile.Instruction i) ins.add(i.opcode().name().toLowerCase());
        });
        var code = f.findAttribute(Attributes.code()).orElseThrow();
        System.out.println("  JVM: " + ins + " → 명령 " + ins.size() + "개, 최대 스택 " + code.maxStack() + "칸");
        System.out.println("  DEX(설명용 손 번역): [mul-int v0, p0, p1, add-int/2addr v0, p2, return v0] → 명령 3개, 레지스터에 이름을 붙여 바로 계산");
    }

    // ---------- 도우미 ----------

    static String javac(String... args) {
        StringWriter err = new StringWriter();
        int rc = JAVAC.run(new PrintWriter(new StringWriter()), new PrintWriter(err), args);
        return rc == 0 ? "" : err.toString();
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
