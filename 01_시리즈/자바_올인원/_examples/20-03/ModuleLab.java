import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 20-03 모듈 시스템 JPMS — 모듈 셋(shop.api · shop.core · shop.app)으로
 *   ① 기본: module-info, --module-path, -m, --describe-module, 해석 과정
 *   ② 읽기(requires)와 requires transitive   ③ 내보내기(exports) vs 열기(opens) — 컴파일·리플렉션
 *   ④ 시작할 때 막히는 것: 없는 모듈, 분할 패키지, 순환   ⑤ requires static
 *   ⑥ 이름 없는 모듈(클래스 경로)과의 관계   ⑦ 모듈 레이어로 두 버전 함께 올리기
 *   java -Dstdout.encoding=UTF-8 ModuleLab.java
 */
public class ModuleLab {
    static final Path W = Path.of("work");
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow(), JAR = ToolProvider.findFirst("jar").orElseThrow();
    static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    public static void main(String[] a) throws Exception {
        clean(W);
        basics();
        readability();
        exportsOpens();
        startupChecks();
        requiresStatic();
        unnamed();
        layers();
    }

    // ── ① 기본 ─────────────────────────────────────────────
    static void basics() throws Exception {
        System.out.println("① 기본 — shop.app → shop.core → shop.api");
        write("s1/shop.api/module-info.java", "module shop.api { exports shop.api; exports shop.internal to shop.core; }");   // 친구 모듈에만
        write("s1/shop.api/shop/api/Item.java", "package shop.api; public record Item(String name, int price) {}");
        write("s1/shop.api/shop/internal/Pricing.java", "package shop.internal; public class Pricing { public static int vat(int p) { return p / 10; } private static String secret() { return \"내부 비밀\"; } }");
        write("s1/shop.core/module-info.java", "module shop.core { requires transitive shop.api; exports shop.core; }");
        write("s1/shop.core/shop/core/Cart.java", "package shop.core; import shop.api.Item; import java.util.*; public class Cart { final List<Item> items = new ArrayList<>(); public Cart add(Item i) { items.add(i); return this; } public int total() { return items.stream().mapToInt(Item::price).sum() + items.stream().mapToInt(i -> shop.internal.Pricing.vat(i.price())).sum(); } }");
        write("s1/shop.app/module-info.java", "module shop.app { requires shop.core; }");
        write("s1/shop.app/shop/app/Main.java", """
                package shop.app;
                import shop.api.Item;
                import shop.core.Cart;
                public class Main {
                    public static void main(String[] a) {
                        int total = new Cart().add(new Item("책", 12000)).add(new Item("펜", 3000)).total();
                        Module m = Main.class.getModule();
                        System.out.println("   합계 " + total + "원 · 내 모듈 " + m.getName() + " · Item의 모듈 " + Item.class.getModule().getName()
                                + " · shop.api 읽음? " + m.canRead(Item.class.getModule()) + " · String의 모듈 " + String.class.getModule().getName());
                    }
                }
                """);
        compile("s1", "--module-source-path", W.resolve("s1").toString(), "-d", W.resolve("s1out").toString(), "--module", "shop.api,shop.core,shop.app");
        run("java --module-path s1out -m shop.app/shop.app.Main", "-Dstdout.encoding=UTF-8", "--module-path", "s1out", "-m", "shop.app/shop.app.Main");
        run("java --module-path s1out --describe-module shop.core", "--module-path", "s1out", "--describe-module", "shop.core");
        System.out.println("   $ java --show-module-resolution … (shop.로 시작하는 줄)");
        exec(List.of(JAVA, "--module-path", "s1out", "--show-module-resolution", "-m", "shop.app/shop.app.Main")).lines()
                .filter(l -> l.startsWith("root shop") || l.startsWith("shop.")).forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString(), "work")));
        long n = exec(List.of(JAVA, "--list-modules")).lines().filter(l -> !l.isBlank()).count();
        System.out.println("   java --list-modules → JDK 모듈 " + n + "개 (예: " + exec(List.of(JAVA, "--list-modules")).lines().limit(3).toList() + " …)");
    }

    // ── ② 읽기 ─────────────────────────────────────────────
    static void readability() throws Exception {
        System.out.println("\n② 읽기 — shop.core가 requires transitive가 아니라 그냥 requires shop.api라면");
        copyTree(W.resolve("s1"), W.resolve("s2"));
        write("s2/shop.core/module-info.java", "module shop.core { requires shop.api; exports shop.core; }");
        compileExpectFail("s2", "--module-source-path", W.resolve("s2").toString(), "-d", W.resolve("s2out").toString(), "--module", "shop.api,shop.core,shop.app");
    }

    // ── ③ exports vs opens ────────────────────────────────
    static void exportsOpens() throws Exception {
        System.out.println("\n③ 내보내지 않은 패키지 shop.internal");
        copyTree(W.resolve("s1"), W.resolve("s3"));
        write("s3/shop.app/shop/app/Peek.java", "package shop.app; public class Peek { int x = shop.internal.Pricing.vat(1000); }");
        System.out.println("   [컴파일] shop.app이 shop.internal.Pricing을 직접 쓰면:");
        compileExpectFail("s3", "--module-source-path", W.resolve("s3").toString(), "-d", W.resolve("s3out").toString(), "--module", "shop.api,shop.core,shop.app");
        Files.delete(W.resolve("s3/shop.app/shop/app/Peek.java"));
        String reflect = """
                package shop.app;
                public class Reflect {
                    public static void main(String[] a) throws Exception {
                        Class<?> c = Class.forName("shop.internal.Pricing");
                        System.out.println("   Class.forName 성공: " + c.getName() + " · 패키지 내보냄? " + c.getModule().isExported("shop.internal")
                                + " · 나에게 열림? " + c.getModule().isOpen("shop.internal", Reflect.class.getModule()));
                        try { System.out.println("   public vat(1000) 호출 → " + c.getMethod("vat", int.class).invoke(null, 1000)); }
                        catch (Exception e) { System.out.println("   public vat(1000) 호출 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                        try { var m = c.getDeclaredMethod("secret"); m.setAccessible(true); System.out.println("   private secret() → " + m.invoke(null)); }
                        catch (Exception e) { System.out.println("   private secret() → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                    }
                }
                """;
        write("s3/shop.app/shop/app/Reflect.java", reflect);
        for (String[] v : new String[][] { { "exports shop.api; exports shop.internal to shop.core;", "shop.core에만 내보냄(기본)" },
                { "exports shop.api; exports shop.internal to shop.core, shop.app;", "shop.app에도 한정 내보내기" },
                { "exports shop.api; exports shop.internal to shop.core; opens shop.internal;", "opens shop.internal 추가" } }) {
            write("s3/shop.api/module-info.java", "module shop.api { " + v[0] + " }");
            compile("s3", "--module-source-path", W.resolve("s3").toString(), "-d", W.resolve("s3out").toString(), "--module", "shop.api,shop.core,shop.app");
            System.out.println("   [shop.api: " + v[1] + "]");
            exec(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--module-path", "s3out", "-m", "shop.app/shop.app.Reflect")).lines().forEach(l -> System.out.println("  " + l));
        }
        System.out.println("   [명령줄로 열기] --add-opens shop.api/shop.internal=shop.app (module-info는 기본으로 되돌림)");
        write("s3/shop.api/module-info.java", "module shop.api { exports shop.api; exports shop.internal to shop.core; }");
        compile("s3", "--module-source-path", W.resolve("s3").toString(), "-d", W.resolve("s3out").toString(), "--module", "shop.api,shop.core,shop.app");
        exec(List.of(JAVA, "-Dstdout.encoding=UTF-8", "--add-opens", "shop.api/shop.internal=shop.app", "--module-path", "s3out", "-m", "shop.app/shop.app.Reflect")).lines().forEach(l -> System.out.println("  " + l));
    }

    // ── ④ 시작할 때 막히는 것 ──────────────────────────────
    static void startupChecks() throws Exception {
        System.out.println("\n④ 시작할 때 막히는 것");
        // 없는 모듈: shop.core를 빼고 실행
        Path partial = W.resolve("s4-missing");
        copyTree(W.resolve("s1out/shop.api"), partial.resolve("shop.api"));
        copyTree(W.resolve("s1out/shop.app"), partial.resolve("shop.app"));
        run("shop.core를 빼고 실행", "--module-path", "s4-missing", "-m", "shop.app/shop.app.Main");
        // 분할 패키지: shop.extra 모듈에도 shop.api 패키지
        write("s4/shop.extra/module-info.java", "module shop.extra { exports shop.api.extra; }");
        write("s4/shop.extra/shop/api/Helper.java", "package shop.api; public class Helper {}");        // shop.api 패키지를 또 정의
        write("s4/shop.extra/shop/api/extra/X.java", "package shop.api.extra; public class X {}");
        compile("s4", "--module-path", "s1out", "-d", W.resolve("s4out/shop.extra").toString(),
                W.resolve("s4/shop.extra/module-info.java").toString(), W.resolve("s4/shop.extra/shop/api/Helper.java").toString(), W.resolve("s4/shop.extra/shop/api/extra/X.java").toString());
        run("shop.extra(같은 shop.api 패키지를 가진 모듈)를 함께 올리면", "--module-path", "s1out" + File.pathSeparator + "s4out", "--add-modules", "shop.extra", "-m", "shop.app/shop.app.Main");
        // 순환
        write("s5/a.one/module-info.java", "module a.one { requires a.two; }");
        write("s5/a.two/module-info.java", "module a.two { requires a.one; }");
        System.out.println("   [컴파일] a.one ↔ a.two 서로 requires:");
        compileExpectFail("s5", "--module-source-path", W.resolve("s5").toString(), "-d", W.resolve("s5out").toString(), "--module", "a.one,a.two");
    }

    // ── ⑤ requires static ─────────────────────────────────
    static void requiresStatic() throws Exception {
        System.out.println("\n⑤ requires static — 컴파일 땐 필수, 실행 땐 선택");
        write("s6/opt.metrics/module-info.java", "module opt.metrics { exports opt.metrics; }");
        write("s6/opt.metrics/opt/metrics/Meter.java", "package opt.metrics; public class Meter { public static void mark(String s) { System.out.println(\"     [metrics] \" + s); } }");
        write("s6/opt.app/module-info.java", "module opt.app { requires static opt.metrics; }");
        write("s6/opt.app/opt/app/Main.java", """
                package opt.app;
                public class Main {
                    public static void main(String[] a) {
                        boolean has = ModuleLayer.boot().findModule("opt.metrics").isPresent();
                        System.out.println("   opt.metrics 있음? " + has);
                        if (has) opt.metrics.Meter.mark("주문 1건");
                        try { opt.metrics.Meter.mark("확인 없이 호출"); }
                        catch (Throwable e) { System.out.println("   확인 없이 호출 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
                    }
                }
                """);
        compile("s6", "--module-source-path", W.resolve("s6").toString(), "-d", W.resolve("s6out").toString(), "--module", "opt.metrics,opt.app");
        run("opt.metrics가 모듈 경로에 있어도 (--add-modules 없이)", "-Dstdout.encoding=UTF-8", "--module-path", "s6out", "-m", "opt.app/opt.app.Main");
        run("--add-modules opt.metrics", "-Dstdout.encoding=UTF-8", "--module-path", "s6out", "--add-modules", "opt.metrics", "-m", "opt.app/opt.app.Main");
    }

    // ── ⑥ 이름 없는 모듈 ───────────────────────────────────
    static void unnamed() throws Exception {
        System.out.println("\n⑥ 이름 없는 모듈 — 클래스 경로의 코드");
        write("s7/Legacy.java", """
                public class Legacy {
                    public static void main(String[] a) throws Exception {
                        Module m = Legacy.class.getModule();
                        System.out.println("   클래스 경로의 Legacy → 모듈 이름 " + m.getName() + " · isNamed " + m.isNamed()
                                + " · shop.api 읽음? " + m.canRead(shop.api.Item.class.getModule()));
                        System.out.println("   " + new shop.api.Item("컵", 5000));
                        try { System.out.println("   내보내지 않은 shop.internal → " + Class.forName("shop.internal.Pricing").getMethod("vat", int.class).invoke(null, 5000)); }
                        catch (Exception e) { System.out.println("   내보내지 않은 shop.internal → " + e.getClass().getSimpleName() + ": " + e.getMessage().replaceAll("@[0-9a-f]+", "@…")); }
                    }
                }
                """);
        compile("s7", "--module-path", W.resolve("s1out").toString(), "--add-modules", "shop.api", "-d", W.resolve("s7out").toString(), W.resolve("s7/Legacy.java").toString());
        run("java --module-path s1out --add-modules shop.api -cp s7out Legacy", "-Dstdout.encoding=UTF-8", "--module-path", "s1out", "--add-modules", "shop.api", "-cp", "s7out", "Legacy");
        write("s8/named.user/module-info.java", "module named.user { }");
        write("s8/named.user/named/user/U.java", "package named.user; public class U { Object o = new Legacy(); }");
        System.out.println("   [컴파일] 이름 있는 모듈이 클래스 경로의 클래스(Legacy)를 쓰려 하면:");
        compileExpectFail("s8", "-cp", W.resolve("s7out").toString(), "-d", W.resolve("s8out").toString(),
                W.resolve("s8/named.user/module-info.java").toString(), W.resolve("s8/named.user/named/user/U.java").toString());
    }

    // ── ⑦ 모듈 레이어 ──────────────────────────────────────
    static void layers() throws Exception {
        System.out.println("\n⑦ 모듈 레이어 — money 1.0과 2.0을 한 JVM에 (20-02의 다이아몬드)");
        for (String v : List.of("1", "2")) {
            write("s9-v" + v + "/money/module-info.java", "module money { exports money; }");
            write("s9-v" + v + "/money/money/Money.java", "package money; public class Money { public static String version() { return \"" + v + ".0\"; } public static String "
                    + (v.equals("1") ? "format(int w)" : "format(long w)") + " { return String.format(\"%,d원(v" + v + ")\", w); } }");
            compile("s9-v" + v, "--module-source-path", W.resolve("s9-v" + v).toString(), "-d", W.resolve("s9out-v" + v).toString(), "--module", "money");
        }
        String runner = """
                import java.lang.module.*;
                import java.nio.file.*;
                import java.util.*;
                public class Layers {
                    public static void main(String[] a) throws Exception {
                        ModuleLayer boot = ModuleLayer.boot();
                        List<ModuleLayer> layers = new ArrayList<>();
                        for (String v : List.of("1", "2")) {
                            ModuleFinder finder = ModuleFinder.of(Path.of("s9out-v" + v));
                            Configuration cf = boot.configuration().resolve(finder, ModuleFinder.of(), Set.of("money"));
                            ModuleLayer layer = boot.defineModulesWithOneLoader(cf, ClassLoader.getSystemClassLoader());
                            layers.add(layer);
                            Class<?> money = layer.findLoader("money").loadClass("money.Money");
                            System.out.println("   레이어 v" + v + ": " + money.getMethod("version").invoke(null) + " · 로더 " + money.getClassLoader()
                                    .toString().replaceAll("@[0-9a-f]+", "@…") + " · format " + Arrays.stream(money.getMethods()).filter(m -> m.getName().equals("format")).findFirst().orElseThrow().getParameterTypes()[0]);
                        }
                        Class<?> m1 = layers.get(0).findLoader("money").loadClass("money.Money"), m2 = layers.get(1).findLoader("money").loadClass("money.Money");
                        System.out.println("   같은 이름 money.Money 두 개 — 같은 클래스? " + (m1 == m2) + " · 부트 레이어에 money? " + boot.findModule("money").isPresent());
                        try {
                            ModuleFinder both = ModuleFinder.of(Path.of("s9out-v1"), Path.of("s9out-v2"));
                            Configuration cf = boot.configuration().resolve(both, ModuleFinder.of(), Set.of("money"));
                            System.out.println("   한 레이어에 ModuleFinder.of(v1, v2)를 주면 → money 모듈 하나만, 출처 " + cf.findModule("money").orElseThrow().reference().location().orElseThrow().toString().replaceAll(".*/(s9out-v\\\\d)/.*", "$1") + " (앞 경로가 이김)");
                        } catch (Exception e) { System.out.println("   한 레이어 → " + e); }
                    }
                }
                """;
        write("s9/Layers.java", runner);
        compile("s9", "-d", W.resolve("s9run").toString(), W.resolve("s9/Layers.java").toString());
        run("java -cp s9run Layers", "-Dstdout.encoding=UTF-8", "-cp", "s9run", "Layers");
    }

    // ── 도우미 ─────────────────────────────────────────────
    static void write(String rel, String content) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, content); }
    static void compile(String label, String... args) {
        StringWriter out = new StringWriter();
        if (JAVAC.run(new PrintWriter(out), new PrintWriter(out), args) != 0) throw new IllegalStateException(label + ":\n" + out);
    }
    static void compileExpectFail(String label, String... args) {
        StringWriter out = new StringWriter();
        int rc = JAVAC.run(new PrintWriter(out), new PrintWriter(out), args);
        System.out.println("     javac 종료 코드 " + rc);
        out.toString().lines().filter(l -> l.contains("error:") || l.contains("(package")).limit(4)
                .forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString() + "/", "").replace(W + "/", "")));
    }
    static void run(String label, String... args) throws Exception {
        System.out.println("   $ " + label);
        List<String> cmd = new ArrayList<>(List.of(JAVA));
        cmd.addAll(List.of(args));
        exec(cmd).lines().limit(8).forEach(l -> System.out.println("     " + l.replace(W.toAbsolutePath().toString(), "work")));
    }
    static String exec(List<String> cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n"));
    }
    static void copyTree(Path from, Path to) throws IOException {
        try (Stream<Path> s = Files.walk(from)) {
            for (Path p : s.toList()) { Path t = to.resolve(from.relativize(p).toString()); if (Files.isDirectory(p)) Files.createDirectories(t); else Files.copy(p, t, StandardCopyOption.REPLACE_EXISTING); }
        }
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
