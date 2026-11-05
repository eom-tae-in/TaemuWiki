import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.classfile.ClassFile;
import java.lang.classfile.ClassModel;
import java.lang.classfile.CodeElement;
import java.lang.classfile.Instruction;
import java.lang.classfile.MethodModel;
import java.lang.classfile.Opcode;
import java.lang.classfile.instruction.InvokeDynamicInstruction;
import java.lang.classfile.instruction.InvokeInstruction;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 99-03 바이트코드 명령어 레퍼런스 실습: JDK의 Class-File API(☕24+)로 명령어 표를 만들고, java.base 전체에서 명령어를 세요.
 * 실행: java -Dstdout.encoding=UTF-8 BytecodeLab.java            (약 15초, work/는 끝나면 지워요)
 *       명령어 표를 마크다운으로: java -Dstdout.encoding=UTF-8 BytecodeLab.java --table
 */
public class BytecodeLab {
    static final Path WORK = Path.of("work");

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--table")) { table(); return; }
        deleteWork();
        Files.createDirectories(WORK);
        try {
            opcodes();
            javaBase();
            mapping();
        } finally {
            deleteWork();
        }
    }

    // ───────────── ① 명령어 목록 ─────────────
    static void opcodes() {
        Opcode[] all = Opcode.values();
        long wide = Stream.of(all).filter(Opcode::isWide).count();
        Map<Opcode.Kind, Integer> byKind = new EnumMap<>(Opcode.Kind.class);
        for (Opcode o : all) if (!o.isWide()) byKind.merge(o.kind(), 1, Integer::sum);
        long variable = Stream.of(all).filter(o -> !o.isWide() && o.sizeIfFixed() < 0).count();
        System.out.printf("① java.lang.classfile.Opcode: 상수 %d개 = 1바이트 명령 %d개 + wide 형태 %d개 · 길이가 고정이 아닌 명령 %d개(%s)%n",
                all.length, all.length - wide, wide, variable,
                Stream.of(all).filter(o -> !o.isWide() && o.sizeIfFixed() < 0).map(o -> o.name().toLowerCase()).collect(Collectors.joining(", ")));
        int max = Stream.of(all).filter(o -> !o.isWide()).mapToInt(Opcode::bytecode).max().orElse(0);
        Set<Integer> used = Stream.of(all).filter(o -> !o.isWide()).map(Opcode::bytecode).collect(Collectors.toSet());
        List<String> holes = new ArrayList<>();
        for (int v = 0; v <= max; v++) if (!used.contains(v)) holes.add(String.format("0x%02X", v));
        System.out.printf("  1바이트 명령의 값 범위 0x00~0x%02X · 그 안의 빈 값 %s · 목록 밖: 0xCA breakpoint(디버거용), 0xFE·0xFF impdep1·2(JVM 내부용)%n", max, holes);
        System.out.println("  종류별 개수: " + byKind.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" · ")));
    }

    static void table() {
        System.out.println("| 값 | 명령 | 종류 | 길이(바이트) | wide 형태 |");
        System.out.println("|---|---|---|---|---|");
        Set<String> wides = Stream.of(Opcode.values()).filter(Opcode::isWide).map(o -> o.name().replace("_W", "")).collect(Collectors.toSet());
        for (Opcode o : Opcode.values()) {
            if (o.isWide()) continue;
            String size = o.sizeIfFixed() < 0 ? "가변" : String.valueOf(o.sizeIfFixed());
            String w = wides.contains(o.name()) ? "있음" : "";
            System.out.printf("| 0x%02X | `%s` | %s | %s | %s |%n", o.bytecode(), o.name().toLowerCase(), o.kind(), size, w);
        }
    }

    // ───────────── ② java.base에서 명령어 세기 ─────────────
    static void javaBase() throws IOException {
        long t = System.nanoTime();
        FileSystem jrt = FileSystems.getFileSystem(URI.create("jrt:/"));
        Map<Opcode, Long> count = new EnumMap<>(Opcode.class);
        long classes = 0, methods = 0, insns = 0, bytes = 0;
        Map<String, Long> indyBoot = new java.util.TreeMap<>();
        try (Stream<Path> s = Files.walk(jrt.getPath("/modules/java.base"))) {
            for (Path p : s.filter(x -> x.toString().endsWith(".class") && !x.toString().endsWith("module-info.class")).toList()) {
                byte[] b = Files.readAllBytes(p);
                bytes += b.length;
                ClassModel cm = ClassFile.of().parse(b);
                classes++;
                for (MethodModel m : cm.methods()) {
                    var code = m.code();
                    if (code.isEmpty()) continue;
                    methods++;
                    for (CodeElement e : code.get()) {
                        if (e instanceof Instruction i) {
                            count.merge(i.opcode(), 1L, Long::sum);
                            insns++;
                            if (i instanceof InvokeDynamicInstruction indy)
                                indyBoot.merge(indy.bootstrapMethod().owner().displayName() + "." + indy.bootstrapMethod().methodName(), 1L, Long::sum);
                        }
                    }
                }
            }
        }
        long ms = (System.nanoTime() - t) / 1_000_000;
        System.out.printf("② java.base 전체(JDK %s): 클래스 %,d개(%,d KB) · 코드가 있는 메서드 %,d개 · 명령어 %,d개 (%,d ms)%n",
                System.getProperty("java.version"), classes, bytes >> 10, methods, insns, ms);
        long finalInsns = insns;
        System.out.println("  가장 많이 쓰인 명령 15개: " + count.entrySet().stream().sorted(Map.Entry.<Opcode, Long>comparingByValue().reversed()).limit(15)
                .map(e -> String.format("%s %.1f%%", e.getKey().name().toLowerCase(), e.getValue() * 100.0 / finalInsns)).collect(Collectors.joining(" · ")));
        Map<Opcode.Kind, Long> byKind = new EnumMap<>(Opcode.Kind.class);
        count.forEach((o, n) -> byKind.merge(o.kind(), n, Long::sum));
        System.out.println("  종류별 비율: " + byKind.entrySet().stream().sorted(Map.Entry.<Opcode.Kind, Long>comparingByValue().reversed()).limit(10)
                .map(e -> String.format("%s %.1f%%", e.getKey(), e.getValue() * 100.0 / finalInsns)).collect(Collectors.joining(" · ")));
        List<String> never = Stream.of(Opcode.values()).filter(o -> !count.containsKey(o)).map(o -> o.name().toLowerCase()).toList();
        System.out.printf("  한 번도 안 나온 명령 %d개: %s%n", never.size(), never);
        System.out.println("  invokedynamic의 부트스트랩 메서드: " + indyBoot.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                .map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(" · ")));
    }

    // ───────────── ③ 자바 문법 → 명령 ─────────────
    static final String SAMPLE = """
            import java.util.List;
            public class Sample {
                record P(int x, int y) {}
                static String concat(String name, int n) { return "hi " + name + n; }
                static int dense(int k) { return switch (k) { case 1 -> 10; case 2 -> 20; case 3 -> 30; default -> 0; }; }
                static int sparse(int k) { return switch (k) { case 1 -> 10; case 1000 -> 20; case 100000 -> 30; default -> 0; }; }
                static int byName(String s) { return switch (s) { case "a" -> 1; case "b" -> 2; default -> 0; }; }
                static Runnable lambda(int v) { return () -> System.out.println(v); }
                static boolean cmp(long a, long b, double c, double d) { return a < b && c > d; }
                static int pattern(Object o) { return o instanceof String s ? s.length() : -1; }
                static boolean recEq(P a, P b) { return a.equals(b); }
                static Object lock = new Object();
                static int sync(int v) { synchronized (lock) { return v + 1; } }
                static int loop(int[] a) { int s = 0; for (int x : a) s += x; return s; }
                static long widen(int i, byte b, char c) { return (long) i + b + c; }
                static Object arrays() { return new int[3][4]; }
                static void tryRes() throws Exception { try (var r = new java.io.StringReader("x")) { r.read(); } }
                static int sw(Object o) { return switch (o) { case Integer i when i > 0 -> 1; case String s -> 2; default -> 3; }; }
                interface Shape { double area(); }
                static double call(Shape s, List<Integer> l) { return s.area() + l.size(); }
            }
            """;

    static void mapping() throws IOException {
        System.out.println("③ 자바 문법이 어떤 명령이 되나 — 작은 클래스를 javac 25로 컴파일해 메서드마다 특징적인 명령만");
        Path src = WORK.resolve("Sample.java");
        Files.writeString(src, SAMPLE);
        StringWriter sw = new StringWriter();
        int rc = java.util.spi.ToolProvider.findFirst("javac").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), "-d", WORK.toString(), src.toString());
        if (rc != 0) throw new IllegalStateException(sw.toString());
        ClassModel cm = ClassFile.of().parse(WORK.resolve("Sample.class"));
        Set<Opcode> boring = Set.of(Opcode.ILOAD_0, Opcode.ILOAD_1, Opcode.ILOAD_2, Opcode.ILOAD_3, Opcode.ALOAD_0, Opcode.ALOAD_1, Opcode.ALOAD_2, Opcode.ALOAD_3,
                Opcode.ISTORE_1, Opcode.ISTORE_2, Opcode.ISTORE_3, Opcode.ASTORE_1, Opcode.ASTORE_2, Opcode.ASTORE_3, Opcode.ILOAD, Opcode.ISTORE, Opcode.ALOAD, Opcode.ASTORE,
                Opcode.ICONST_0, Opcode.ICONST_1, Opcode.ICONST_2, Opcode.ICONST_3, Opcode.ICONST_M1, Opcode.BIPUSH, Opcode.GOTO, Opcode.DUP, Opcode.LLOAD_0, Opcode.LLOAD_2,
                Opcode.DLOAD, Opcode.POP);
        for (MethodModel m : cm.methods()) {
            String name = m.methodName().stringValue();
            if (name.equals("<init>") || name.equals("<clinit>") || name.startsWith("lambda$")) continue;
            Set<String> key = new LinkedHashSet<>();
            for (CodeElement e : m.code().orElseThrow()) {
                if (!(e instanceof Instruction i) || boring.contains(i.opcode())) continue;
                String s = i.opcode().name().toLowerCase();
                if (i instanceof InvokeInstruction inv) s += " " + inv.owner().asInternalName().replaceAll(".*/", "") + "." + inv.name().stringValue();
                if (i instanceof InvokeDynamicInstruction indy) s += " " + indy.bootstrapMethod().methodName();
                key.add(s);
            }
            System.out.printf("  %-8s → %s%n", name, String.join(" · ", key));
        }
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
