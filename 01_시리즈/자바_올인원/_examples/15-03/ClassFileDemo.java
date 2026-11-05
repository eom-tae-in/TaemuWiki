import java.io.*;
import java.nio.file.*;
import java.util.*;
import javax.tools.*;

/**
 * 15-03 클래스 파일 구조 — 직접 만든 파서로 바이트를 읽고, javap와 비교하고, 한계와 상수 인라이닝 함정을 재현.
 *   javac -d out ClassFileDemo.java && java -Dstdout.encoding=UTF-8 -cp out ClassFileDemo
 */
public class ClassFileDemo {
    static final String SAMPLE = """
            public class Sample implements Comparable<Sample>, java.io.Serializable {
                public static final int LIMIT = 42;
                static final String GREETING = "안녕";
                private final String name;
                private int count;
                public Sample(String name) { this.name = name; }
                public int next() { return ++count; }
                @Override public int compareTo(Sample o) { return name.compareTo(o.name); }
                public Runnable task() { return () -> System.out.println(GREETING + name); }
            }
            """;
    static final String[] TAG = new String[21];
    static {
        TAG[1] = "Utf8"; TAG[3] = "Integer"; TAG[4] = "Float"; TAG[5] = "Long"; TAG[6] = "Double"; TAG[7] = "Class"; TAG[8] = "String";
        TAG[9] = "Fieldref"; TAG[10] = "Methodref"; TAG[11] = "InterfaceMethodref"; TAG[12] = "NameAndType"; TAG[15] = "MethodHandle";
        TAG[16] = "MethodType"; TAG[17] = "Dynamic"; TAG[18] = "InvokeDynamic"; TAG[19] = "Module"; TAG[20] = "Package";
    }

    public static void main(String[] a) throws Exception {
        Path dir = Files.createTempDirectory("cf");
        Files.writeString(dir.resolve("Sample.java"), SAMPLE);
        compile(dir, "-encoding", "UTF-8", "-d", dir.toString(), dir.resolve("Sample.java").toString());
        byte[] b = Files.readAllBytes(dir.resolve("Sample.class"));
        parse(b);
        javap(dir);
        debugSizes(dir);
        limits(dir);
        inlining(dir);
    }

    static List<String> compile(Path dir, String... args) {
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        DiagnosticCollector<JavaFileObject> dc = new DiagnosticCollector<>();
        List<String> opts = new ArrayList<>(), files = new ArrayList<>();
        for (String s : args) (s.endsWith(".java") ? files : opts).add(s);
        try (var fm = jc.getStandardFileManager(dc, Locale.ROOT, null)) {
            jc.getTask(null, fm, dc, opts, null, fm.getJavaFileObjectsFromStrings(files)).call();
        } catch (IOException e) { throw new UncheckedIOException(e); }
        List<String> msgs = new ArrayList<>();
        for (var d : dc.getDiagnostics()) if (d.getKind() == Diagnostic.Kind.ERROR) msgs.add(d.getMessage(Locale.ROOT));
        return msgs;
    }

    // ───────────── ① 직접 만든 파서 ─────────────
    static String[] utf8;
    static int[] tags;
    static void parse(byte[] b) throws IOException {
        System.out.println("① Sample.class(" + b.length + "바이트)를 직접 읽기");
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(b));
        int magic = in.readInt(), minor = in.readUnsignedShort(), major = in.readUnsignedShort(), cpCount = in.readUnsignedShort();
        System.out.printf("   magic %08X · minor %d · major %d · constant_pool_count %d (실제 항목 %d개, 0번은 비어 있음)%n", magic, minor, major, cpCount, cpCount - 1);
        utf8 = new String[cpCount]; tags = new int[cpCount];
        int[][] refs = new int[cpCount][];
        Map<String, Integer> byTag = new LinkedHashMap<>();
        int cpStart = 10;
        for (int i = 1; i < cpCount; i++) {
            int tag = in.readUnsignedByte(); tags[i] = tag;
            byTag.merge(TAG[tag], 1, Integer::sum);
            switch (tag) {
                case 1 -> utf8[i] = in.readUTF();
                case 3, 4 -> in.readInt();
                case 5, 6 -> { in.readLong(); i++; }
                case 7, 8, 16, 19, 20 -> refs[i] = new int[] { in.readUnsignedShort() };
                case 9, 10, 11, 12, 17, 18 -> refs[i] = new int[] { in.readUnsignedShort(), in.readUnsignedShort() };
                case 15 -> { in.readUnsignedByte(); refs[i] = new int[] { in.readUnsignedShort() }; }
                default -> throw new IllegalStateException("tag " + tag);
            }
        }
        int cpBytes = b.length - in.available() - cpStart;
        System.out.println("   상수 풀 종류별: " + byTag + " · 상수 풀이 차지한 바이트 " + cpBytes + " (" + (100 * cpBytes / b.length) + "%)");
        System.out.print("   앞의 몇 항목: ");
        for (int i = 1; i <= 6; i++) System.out.print("#" + i + " " + TAG[tags[i]] + (refs[i] != null ? " " + Arrays.toString(refs[i]).replace(" ", "") : " \"" + utf8[i] + "\"") + (i < 6 ? " · " : "\n"));
        int access = in.readUnsignedShort(), thisC = in.readUnsignedShort(), superC = in.readUnsignedShort(), ifCount = in.readUnsignedShort();
        List<String> ifs = new ArrayList<>();
        for (int i = 0; i < ifCount; i++) ifs.add(cls(refs, in.readUnsignedShort()));
        System.out.printf("   access_flags 0x%04X · this %s · super %s · interfaces %s%n", access, cls(refs, thisC), cls(refs, superC), ifs);
        int fc = in.readUnsignedShort();
        for (int i = 0; i < fc; i++) {
            int fa = in.readUnsignedShort(); String n = utf8[in.readUnsignedShort()], d = utf8[in.readUnsignedShort()];
            System.out.printf("   필드  0x%04X %-9s %-20s 속성 %s%n", fa, n, d, attrs(in));
        }
        int mc = in.readUnsignedShort();
        for (int i = 0; i < mc; i++) {
            int ma = in.readUnsignedShort(); String n = utf8[in.readUnsignedShort()], d = utf8[in.readUnsignedShort()];
            System.out.printf("   메서드 0x%04X %-24s %-28s 속성 %s%n", ma, n, d, attrs(in));
        }
        System.out.println("   클래스 속성 " + attrs(in) + " · 남은 바이트 " + in.available());
    }
    static String cls(int[][] refs, int idx) { return utf8[refs[idx][0]]; }
    static String attrs(DataInputStream in) throws IOException {
        int n = in.readUnsignedShort();
        List<String> out = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            String name = utf8[in.readUnsignedShort()]; int len = in.readInt();
            byte[] body = in.readNBytes(len);
            if (name.equals("Code")) {
                DataInputStream c = new DataInputStream(new ByteArrayInputStream(body));
                int maxStack = c.readUnsignedShort(), maxLocals = c.readUnsignedShort(), codeLen = c.readInt();
                c.skipNBytes(codeLen);
                int exc = c.readUnsignedShort(); c.skipNBytes(exc * 8L);
                out.add("Code(" + len + "B: stack " + maxStack + ", locals " + maxLocals + ", 바이트코드 " + codeLen + "B, 하위 " + attrs(c) + ")");
            } else out.add(name + "(" + len + "B)");
        }
        return out.toString();
    }

    // ───────────── ② javap와 비교 ─────────────
    static void javap(Path dir) throws Exception {
        System.out.println("② 같은 파일을 javap -v -p로 (일부 줄만)");
        String jp = Path.of(System.getProperty("java.home"), "bin", "javap").toString();
        Process p = new ProcessBuilder(jp, "-v", "-p", "-J-Dstdout.encoding=UTF-8", "-cp", dir.toString(), "Sample").redirectErrorStream(true).start();
        List<String> lines = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        p.waitFor();
        for (String l : lines) {
            String t = l.strip();
            if (t.startsWith("minor version") || t.startsWith("major version") || t.startsWith("flags:") && l.startsWith("  flags")
                    || t.matches("#([1-9]|1[0-2]) = .*") || t.startsWith("public int compareTo(java.lang.Object)") || t.contains("ACC_BRIDGE")
                    || t.startsWith("ConstantValue") || t.startsWith("BootstrapMethods") || t.startsWith("InnerClasses") || t.startsWith("SourceFile"))
                System.out.println("   " + t);
        }
    }

    // ───────────── ③ 디버그 정보와 크기 ─────────────
    static void debugSizes(Path dir) throws Exception {
        System.out.println("③ 같은 소스, 디버그 정보 옵션별 Sample.class 크기");
        for (String g : new String[] { "-g:none", "(기본: -g:source,lines)", "-g" }) {
            Path out = Files.createTempDirectory(dir, "g");
            List<String> args = new ArrayList<>(List.of("-encoding", "UTF-8", "-d", out.toString()));
            if (g.startsWith("-")) args.add(0, g);
            args.add(dir.resolve("Sample.java").toString());
            compile(dir, args.toArray(String[]::new));
            byte[] b = Files.readAllBytes(out.resolve("Sample.class"));
            String s = new String(b, "ISO-8859-1");
            System.out.printf("   %-24s %,5d 바이트 · SourceFile %s · LineNumberTable %s · LocalVariableTable %s%n", g, b.length,
                    s.contains("SourceFile") ? "있음" : "없음", s.contains("LineNumberTable") ? "있음" : "없음", s.contains("LocalVariableTable") ? "있음" : "없음");
        }
    }

    // ───────────── ④ 클래스 파일의 한계 ─────────────
    static void limits(Path dir) throws Exception {
        System.out.println("④ 클래스 파일 형식이 정한 한계 — javac가 거부하는 순간");
        StringBuilder big = new StringBuilder("public class BigCode { static int[] T = {");
        for (int i = 0; i < 12_000; i++) big.append(i).append(',');
        big.append("}; }");
        StringBuilder many = new StringBuilder("public class ManyConst {");
        for (int i = 0; i < 35_000; i++) many.append("static final String S").append(i).append(" = \"v").append(i).append("\";");
        many.append("}");
        String longStr = "public class LongStr { static final String S = \"" + "가".repeat(22_000) + "\"; }";
        String okStr = "public class OkStr { static final String S = \"" + "가".repeat(21_845) + "\"; }";
        String[][] cases = { { "BigCode", big.toString(), "배열 초기값 1만 2천 개 → <clinit> 바이트코드가 64 KiB를 넘음" },
                { "ManyConst", many.toString(), "상수 3만 5천 개 → 상수 풀 항목 65,535개 초과" },
                { "LongStr", longStr, "'가' 22,000자 문자열(UTF-8 66,000바이트) → 한 Utf8 항목은 65,535바이트까지" },
                { "OkStr", okStr, "'가' 21,845자 (65,535바이트) → 딱 한계" } };
        for (String[] c : cases) {
            Path src = dir.resolve(c[0] + ".java");
            Files.writeString(src, c[1]);
            List<String> errs = compile(dir, "-encoding", "UTF-8", "-d", dir.toString(), src.toString());
            System.out.printf("   %-10s %-62s → %s%n", c[0], c[2], errs.isEmpty() ? "컴파일 성공 (" + Files.size(dir.resolve(c[0] + ".class")) + "바이트)" : "javac: " + errs.get(0));
        }
    }

    // ───────────── ⑤ 상수 인라이닝 함정 ─────────────
    static void inlining(Path dir) throws Exception {
        System.out.println("⑤ static final 상수는 쓰는 쪽 클래스 파일에 값이 복사돼요");
        Path d = Files.createTempDirectory(dir, "inl");
        Files.writeString(d.resolve("Config.java"), "public class Config { public static final int TIMEOUT = 1000; public static final Integer BOXED = 1000; }");
        Files.writeString(d.resolve("Client.java"), "public class Client { public static void main(String[] a) { System.out.println(\"t=\" + Config.TIMEOUT + \" b=\" + Config.BOXED); } }");
        compile(d, "-d", d.toString(), d.resolve("Config.java").toString(), d.resolve("Client.java").toString());
        String java = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        System.out.println("   처음 컴파일:                 " + run(java, "-cp", d.toString(), "Client"));
        Files.writeString(d.resolve("Config.java"), "public class Config { public static final int TIMEOUT = 5000; public static final Integer BOXED = 5000; }");
        compile(d, "-d", d.toString(), d.resolve("Config.java").toString());
        System.out.println("   Config만 5000으로 다시 컴파일: " + run(java, "-cp", d.toString(), "Client"));
        String s = new String(Files.readAllBytes(d.resolve("Client.class")), "ISO-8859-1");
        System.out.println("   Client.class 안에 'TIMEOUT'이라는 이름이 있나? " + s.contains("TIMEOUT") + " · 'BOXED'는? " + s.contains("BOXED"));
    }
    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String o = new String(p.getInputStream().readAllBytes()).lines().filter(l -> !l.startsWith("Picked up")).reduce("", (x, y) -> x + y);
        p.waitFor();
        return o;
    }
}
