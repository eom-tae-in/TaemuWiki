import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import java.util.zip.ZipFile;
import org.jf.dexlib2.DexFileFactory;
import org.jf.dexlib2.Opcodes;
import org.jf.dexlib2.dexbacked.DexBackedDexFile;
import org.jf.dexlib2.iface.ClassDef;
import org.jf.dexlib2.iface.Method;
import org.jf.dexlib2.iface.instruction.Instruction;
import org.jf.dexlib2.iface.instruction.ReferenceInstruction;

/** 26-08 ⑤~⑧ 진짜 D8·R8로 DEX 만들기: mvn -q compile exec:exec (R8 도구 18MB를 build/에 한 번 받아요) */
public class DexLab {
    static final String JAVA_HOME = System.getProperty("java.home"), JAVA = JAVA_HOME + "/bin/java", R8_VERSION = "8.13.17";
    static final Path B = Path.of("build/dex"), R8 = Path.of("build/r8lib-" + R8_VERSION + ".jar");

    public static void main(String[] args) throws Exception {
        if (!Files.exists(R8)) try (InputStream in = URI.create("https://storage.googleapis.com/r8-releases/raw/" + R8_VERSION + "/r8lib.jar").toURL().openStream()) { Files.copy(in, R8); }
        clear(B);
        String guava = Stream.of(System.getProperty("java.class.path").split(File.pathSeparator)).filter(p -> p.contains("guava") && !p.contains("failureaccess") && !p.contains("listenable")).findFirst().orElseThrow();
        run(JAVA_HOME + "/bin/javac", "--release", "21", "-cp", guava, "-d", B.resolve("classes").toString(), "sample/shop/Sample.java", "sample/shop/App.java");
        dex();
        backport();
        pool(guava);
        shrink(guava);
    }

    // ⑤ ------------------------------------------------------------------
    static void dex() throws Exception {
        System.out.println("⑤ javac --release 21 → D8 " + R8_VERSION + "(--min-api 26) → 진짜 DEX 명령");
        ClassDef c = clazz(d8("26", classes("Sample")), "Lshop/Sample;");
        for (String m : new String[] {"f", "concat", "lambda", "recordText"}) System.out.println("  " + pad(m) + ops(method(c, m)));
        Method area = method(c, "area");
        System.out.println("  " + pad("area(패턴 switch)") + ops(area).lines().findFirst().orElse("").replaceAll(", (check-cast|const/4|invoke-virtual|move-result|mul-int).*", ", …") + " 모두 " + count(area) + "개 | 부르는 것 " + calls(area));
        List<String> names = new ArrayList<>();
        for (ClassDef d : dexFile(d8("26", classes("Sample"))).getClasses()) names.add(d.getType().replaceAll("^L|;$", "").replace("shop/", ""));
        System.out.println("  D8이 만든 클래스까지 → " + names);
    }

    // ⑥ ------------------------------------------------------------------
    static void backport() throws Exception {
        System.out.println("\n⑥ 새 API를 부르는 메서드 — minSdk에 따라 D8이 남기는 호출");
        String[] ms = {"listOf", "isBlank", "clamp", "toList", "getFirst"};
        System.out.printf("  %-10s", "min-api");
        for (String m : ms) System.out.print(cell(m));
        System.out.println("백포트 목록 크기");
        for (String api : new String[] {"21", "26", "34"}) {
            ClassDef c = clazz(d8(api, classes("Sample")), "Lshop/Sample;");
            System.out.printf("  %-10s", api);
            for (String m : ms) System.out.print(cell(calls(method(c, m)).stream().filter(x -> !x.startsWith("Integer")).findFirst().orElse("?")));
            System.out.println(run(JAVA, "-cp", R8.toString(), "com.android.tools.r8.BackportedMethodList", "--min-api", api, "--lib", JAVA_HOME).lines().filter(l -> l.contains("#")).count() + "개");
        }
    }

    static String cell(String s) {
        s = s.contains("Backport") ? "D8이 넣은 코드" : s;
        int w = s.codePoints().map(c -> c > 0x2E80 ? 2 : 1).sum();
        return s + " ".repeat(Math.max(1, 17 - w));
    }

    // ⑦ ------------------------------------------------------------------
    static void pool(String guava) throws Exception {
        long bytes = 0, utf8 = 0; int n = 0;
        Set<String> unique = new HashSet<>();
        try (ZipFile z = new ZipFile(guava)) {
            for (var e : z.stream().filter(e -> e.getName().endsWith(".class") && !e.getName().startsWith("META-INF")).toList()) {
                byte[] b = z.getInputStream(e).readAllBytes();
                bytes += b.length; n++;
                for (var pe : java.lang.classfile.ClassFile.of().parse(b).constantPool()) if (pe instanceof java.lang.classfile.constantpool.Utf8Entry u) { utf8++; unique.add(u.stringValue()); }
            }
        }
        Path out = B.resolve("guava");
        Files.createDirectories(out);
        run(JAVA, "-cp", R8.toString(), "com.android.tools.r8.D8", "--release", "--lib", JAVA_HOME, "--min-api", "26", "--output", out.toString(), guava);
        DexBackedDexFile d = dexFile(out);
        System.out.println("\n⑦ 문자열 표를 하나로 — " + Path.of(guava).getFileName() + " 전체");
        System.out.printf("  클래스 파일 %,d개, 합계 %,d KB | 상수 풀 문자열 %,d개(서로 다른 것 %,d개)%n", n, bytes / 1024, utf8, unique.size());
        System.out.printf("  classes.dex 1개, %,d KB | 문자열 표 %,d개, 메서드 참조 %,d개(한 DEX의 한계 65,536개)%n", Files.size(out.resolve("classes.dex")) / 1024, d.getStringSection().size(), d.getMethodSection().size());
    }

    // ⑧ ------------------------------------------------------------------
    static void shrink(String guava) throws Exception {
        System.out.println("\n⑧ R8 — 구아바에서 Joiner 하나만 쓰는 앱을 줄이면(결과를 클래스 파일로 받아 JVM에서 실행)");
        Path app = B.resolve("app.jar");
        run(JAVA_HOME + "/bin/jar", "--create", "--file", app.toString(), "-C", B.resolve("classes").toString(), ".");
        System.out.println("  줄이기 전            앱 + 구아바 " + size(app, Path.of(guava)) + " → " + exec(app + File.pathSeparator + guava));
        String keep = "-keep class shop.App { public static void main(java.lang.String[]); }\n-dontwarn **\n-keepattributes LineNumberTable,SourceFile\n-printmapping " + B.resolve("mapping.txt").toAbsolutePath() + "\n";
        Path small = r8("small.jar", keep, app, guava);
        String out = exec(small.toString());
        System.out.println("  R8(main만 지키기)    " + size(small) + " → " + brief2(out));
        Path trace = B.resolve("trace.txt");
        Files.writeString(trace, "java.lang.ArithmeticException: / by zero\n    at " + out.substring(out.indexOf("스택: ") + 4) + "\n");
        System.out.println("  Retrace + mapping.txt로 되돌리면 → " + String.join(" ← ", run(JAVA, "-cp", R8.toString(), "com.android.tools.r8.retrace.Retrace", B.resolve("mapping.txt").toString(), trace.toString()).lines().filter(l -> l.contains("at ")).map(l -> l.strip().substring(3)).toList()));
        String mapping = Files.readString(B.resolve("mapping.txt"));
        System.out.println("  mapping.txt: " + mapping.lines().filter(l -> l.startsWith("com.google.common.base.Joiner ->")).findFirst().map(l -> l.contains("REMOVED") ? "Joiner는 main 안으로 합쳐지고 사라짐" : l).orElse("?") + " | neverCalled 남음? " + mapping.contains("neverCalled") + " | CouponPlugin 남음? " + mapping.contains("shop.CouponPlugin ->"));
        Path kept = r8("kept.jar", keep + "-keep class shop.CouponPlugin { <init>(); }\n", app, guava);
        System.out.println("  + CouponPlugin 지키기 " + size(kept) + " → " + brief2(exec(kept.toString())));
    }

    static String brief2(String s) { return s.replaceAll("(r8-map-id-.{6})[0-9a-f]+", "$1…"); }

    static Path r8(String out, String rules, Path app, String guava) throws Exception {
        Path conf = B.resolve("rules.pro"), o = B.resolve(out);
        Files.writeString(conf, rules);
        run(JAVA, "-cp", R8.toString(), "com.android.tools.r8.R8", "--classfile", "--release", "--lib", JAVA_HOME, "--pg-conf", conf.toString(), "--output", o.toString(), app.toString(), guava);
        return o;
    }

    // ---- 도구 ----
    static String[] classes(String prefix) throws Exception { try (var s = Files.list(B.resolve("classes/shop"))) { return s.map(Path::toString).filter(p -> p.contains("/" + prefix)).sorted().toArray(String[]::new); } }
    static Path d8(String api, String... files) throws Exception {
        Path out = Files.createDirectories(B.resolve("api" + api));
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-cp", R8.toString(), "com.android.tools.r8.D8", "--release", "--lib", JAVA_HOME, "--min-api", api, "--output", out.toString()));
        cmd.addAll(List.of(files));
        if (!Files.exists(out.resolve("classes.dex"))) run(cmd.toArray(String[]::new));
        return out;
    }
    static DexBackedDexFile dexFile(Path dir) throws Exception { return DexFileFactory.loadDexFile(dir.resolve("classes.dex").toFile(), Opcodes.getDefault()); }
    static ClassDef clazz(Path dir, String type) throws Exception { for (ClassDef c : dexFile(dir).getClasses()) if (c.getType().equals(type)) return c; throw new IllegalStateException(type); }
    static Method method(ClassDef c, String name) { for (Method m : c.getMethods()) if (m.getName().equals(name)) return m; throw new IllegalStateException(name); }
    static int count(Method m) { int n = 0; for (var i : m.getImplementation().getInstructions()) n++; return n; }
    static String ops(Method m) {
        List<String> l = new ArrayList<>();
        for (Instruction i : m.getImplementation().getInstructions()) l.add(i.getOpcode().name + (i instanceof ReferenceInstruction r ? " " + brief(r.getReference().toString()) : ""));
        return l.toString();
    }
    static List<String> calls(Method m) {
        Set<String> l = new LinkedHashSet<>();
        for (Instruction i : m.getImplementation().getInstructions()) if (i instanceof ReferenceInstruction r && i.getOpcode().name.startsWith("invoke")) l.add(brief(r.getReference().toString()));
        return l.isEmpty() ? List.of("(호출 없음)") : List.copyOf(l.stream().toList());
    }
    static String brief(String ref) { return ref.replaceAll("\\(.*", "").replaceAll("L?([\\w$]+/)*([\\w$-]+);->", "$2.").replaceAll("^L?([\\w$]+/)*([\\w$-]+);$", "$2"); }
    static String pad(String s) { return s + " ".repeat(Math.max(1, 20 - s.length())) + "→ "; }
    static String size(Path... p) throws Exception { long k = 0; int n = 0; for (Path x : p) { k += Files.size(x); try (ZipFile z = new ZipFile(x.toFile())) { n += z.stream().filter(e -> e.getName().endsWith(".class")).count(); } } return "%,d KB, 클래스 %,d개".formatted(k / 1024, n); }
    static String exec(String cp) throws Exception { return String.join(" | ", run(JAVA, "-Dstdout.encoding=UTF-8", "-cp", cp, "shop.App").strip().lines().toList()); }
    static String run(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
        if (p.waitFor() != 0) throw new IllegalStateException(String.join(" ", cmd) + "\n" + out);
        return out.lines().filter(l -> !l.startsWith("Picked up")).reduce("", (a, b) -> a + b + "\n");
    }
    static void clear(Path d) throws Exception { if (Files.exists(d)) try (var s = Files.walk(d)) { for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } Files.createDirectories(d); }
}
