import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 27-14 Java 26·27 — 같은 코드를 JDK 25·26·27에서 나란히 돌려 "달라진 뒤"를 확인해요. (출발점은 Java26_27Lab.java)
 * 실행: java After26_27.java <JDK 26 폴더> <JDK 27 폴더>
 * 컴파일도 실행도 각 JDK의 javac·java로 해요. 파일은 work26/에만 두고 끝나면 지워요.
 */
public class After26_27 {
    static final Path W = Path.of("work26");
    static final Map<String, Path> JDK = new LinkedHashMap<>();

    public static void main(String[] args) throws Exception {
        if (args.length < 2) {
            System.out.println("사용법: java After26_27.java <JDK 26 폴더> <JDK 27 폴더>");
            return;
        }
        JDK.put("25", Path.of(System.getProperty("java.home")));
        JDK.put("26", Path.of(args[0]));
        JDK.put("27", Path.of(args[1]));
        clean();
        Files.createDirectories(W);
        try {
            versions();
            finalFields();
            applet();
            httpVersions();
            aotAcrossGc();
            gcErgonomics();
            headers();
            tlsGroups();
            jfrSecrets();
            lazyConstant();
            smallChanges();
        } finally {
            clean();
        }
    }

    // ---------- 도우미 ----------

    record Out(String text, int rc) {
        String first() { return text.lines().findFirst().orElse("(출력 없음)"); }
        String line(String part) { return text.lines().filter(l -> l.contains(part)).findFirst().orElse("(없음)").strip(); }
        long count(String prefix) { return text.lines().filter(l -> l.startsWith(prefix)).count(); }
    }

    static Out exec(List<String> cmd) throws Exception {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        pb.environment().remove("_JAVA_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        return new Out(out.strip(), p.waitFor());
    }

    static Out java(String v, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JDK.get(v).resolve("bin/java").toString(), "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8"));
        cmd.addAll(List.of(args));
        return exec(cmd);
    }

    /** 각 JDK의 javac로 컴파일해요. 결과 폴더는 work26/<이름>-<버전>. */
    static Out javac(String v, String name, String source, String... opts) throws Exception {
        Path src = W.resolve(name + "-" + v + "-src").resolve(name + ".java");
        Files.createDirectories(src.getParent());
        Files.writeString(src, source);
        List<String> cmd = new ArrayList<>(List.of(JDK.get(v).resolve("bin/javac").toString(), "-J-Dstderr.encoding=UTF-8", "-d", dir(name, v)));
        cmd.addAll(List.of(opts));
        cmd.add(src.toString());
        Out o = exec(cmd);
        return new Out(o.text().replace(src.getParent() + "/", ""), o.rc());
    }

    static String dir(String name, String v) { return W.resolve(name + "-" + v).toString(); }

    static void head(String s) { System.out.println(s); }

    static void row(String s) { System.out.println("  " + s); }

    // ---------- ⑩~ ----------

    static void versions() throws Exception {
        head("⑩ 나란히 돌릴 JDK 셋");
        for (String v : JDK.keySet()) row("JDK " + v + " → " + java(v, "-version").first());
        System.out.println();
    }

    static final String FF = """
            import java.lang.reflect.Field;
            public class FF {
                static class Cfg { private final int port; private final int max; Cfg(int p) { port = p; max = p; } }
                public static void main(String[] a) throws Exception {
                    Cfg c = new Cfg(8080);
                    for (String n : new String[] {"port", "max"}) {
                        Field f = Cfg.class.getDeclaredField(n);
                        f.setAccessible(true);
                        try { f.setInt(c, 9090); System.out.println(n + " 8080 → " + f.getInt(c)); }
                        catch (IllegalAccessException e) { System.out.println(n + " IllegalAccessException: " + e.getMessage()); }
                    }
                }
            }
            """;

    static void finalFields() throws Exception {
        head("⑪ final 필드 두 개를 리플렉션으로 바꾸기 — 26(JEP 500)부터 경고");
        for (String v : JDK.keySet()) {
            javac(v, "FF", FF);
            Out o = java(v, "-cp", dir("FF", v), "FF");
            row("JDK " + v + " 기본 → " + o.text().lines().filter(l -> !l.startsWith("WARNING")).collect(Collectors.joining(", ")) + " | WARNING " + o.count("WARNING") + "줄");
        }
        System.out.println("  JDK 26의 경고 전문:");
        java("26", "-cp", dir("FF", "26"), "FF").text().lines().filter(l -> l.startsWith("WARNING"))
                .forEach(l -> System.out.println("    " + l.replaceAll("@[0-9a-f]+", "@…").replaceAll("\\(file:[^)]*\\)", "(file:…)")));
        for (String v : List.of("26", "27")) {
            Out deny = java(v, "--illegal-final-field-mutation=deny", "-cp", dir("FF", v), "FF");
            row("JDK " + v + " --illegal-final-field-mutation=deny → " + deny.first().replaceAll("@[0-9a-f]+", "@…"));
        }
        Out ok = java("26", "--enable-final-field-mutation=ALL-UNNAMED", "--illegal-final-field-mutation=deny", "-cp", dir("FF", "26"), "FF");
        row("JDK 26 deny + --enable-final-field-mutation=ALL-UNNAMED → " + ok.text().replace("\n", ", ") + " | WARNING " + ok.count("WARNING") + "줄");
        Out dbg = java("26", "--illegal-final-field-mutation=debug", "-cp", dir("FF", "26"), "FF");
        row("JDK 26 debug → 스택 줄(at …) " + dbg.text().lines().filter(l -> l.strip().startsWith("at ")).count() + "개, 첫 줄: " + dbg.text().lines().filter(l -> l.strip().startsWith("at ")).findFirst().orElse("(없음)").strip());
        System.out.println();
    }

    static void applet() throws Exception {
        head("⑫ 애플릿 API — 26(JEP 504)에서 사라짐");
        for (String v : JDK.keySet()) {
            Out o = javac(v, "A", "public class A extends java.applet.Applet { }\n");
            row("JDK " + v + " extends java.applet.Applet → 종료 코드 " + o.rc() + ", " + o.first().replaceAll("^A\\.java:\\d+: ", ""));
        }
        System.out.println();
    }

    static void httpVersions() throws Exception {
        head("⑬ HttpClient — 26(JEP 517)의 HTTP_3, 기본은 그대로");
        String src = """
                import java.net.http.HttpClient;
                public class HV {
                    public static void main(String[] a) throws Exception {
                        String modes = "없음";
                        try { modes = java.util.Arrays.toString(Class.forName("java.net.http.HttpOption$Http3DiscoveryMode").getEnumConstants()); } catch (ClassNotFoundException e) { }
                        System.out.println(java.util.Arrays.toString(HttpClient.Version.values()) + " | 기본 " + HttpClient.newHttpClient().version() + " | 발견 방식 " + modes);
                    }
                }
                """;
        for (String v : JDK.keySet()) {
            javac(v, "HV", src);
            row("JDK " + v + " → " + java(v, "-cp", dir("HV", v), "HV").first());
        }
        System.out.println();
    }

    static void aotAcrossGc() throws Exception {
        head("⑭ AOT 캐시와 GC — 26(JEP 516)이 정말 바꾼 것 (모두 ZGC로 실행, 시간은 시작~끝 9번의 가운데값)");
        String src = """
                import java.util.*;
                import java.util.stream.*;
                public class App {
                    public static void main(String[] a) {
                        var m = IntStream.range(0, 5000).boxed().collect(Collectors.groupingBy(i -> i % 7, TreeMap::new, Collectors.counting()));
                        System.out.println("앱 결과 " + m.size());
                    }
                }
                """;
        for (String v : JDK.keySet()) {
            javac(v, "App", src);
            String jar = W.resolve("app-" + v + ".jar").toString();
            exec(List.of(JDK.get(v).resolve("bin/jar").toString(), "cf", jar, "-C", dir("App", v), "."));
            StringBuilder sb = new StringBuilder("JDK " + v + " 캐시 없이 " + median(v, "-XX:+UseZGC", "-cp", jar, "App") + "ms");
            String[][] trains = {{"ZGC로 만든 캐시", "-XX:+UseZGC"}, {"G1으로 만든 캐시", "-XX:+UseG1GC"}, {"G1 + -XX:-UseCompressedOops로 만든 캐시", "-XX:+UseG1GC", "-XX:-UseCompressedOops"}};
            for (String[] t : trains) {
                String cache = W.resolve("c-" + v + "-" + t.length + t[1].substring(8, 9) + ".aot").toString();
                List<String> make = new ArrayList<>(List.of(t).subList(1, t.length));
                make.addAll(List.of("-XX:AOTCacheOutput=" + cache, "-cp", jar, "App"));
                java(v, make.toArray(String[]::new));
                Out use = java(v, "-XX:+UseZGC", "-XX:AOTCache=" + cache, "-cp", jar, "App");
                sb.append(" | ").append(t[0]).append(String.format(" %.1fMB → ", Files.size(Path.of(cache)) / 1048576.0));
                sb.append(use.text().contains("Unable to use AOT cache") ? "거부" : "사용 " + median(v, "-XX:+UseZGC", "-XX:AOTCache=" + cache, "-cp", jar, "App") + "ms");
                if (v.equals("26") && t[0].startsWith("G1으로")) why = java(v, "-XX:+UseZGC", "-XX:AOTCache=" + cache, "-Xlog:aot", "-cp", jar, "App").line("saved state").replaceAll("^\\[[ ]*\\] *", "");
            }
            row(sb.toString());
        }
        row("JDK 26이 거부한 이유(-Xlog:aot) → " + why);
        System.out.println();
    }

    static String why = "";

    static long median(String v, String... args) throws Exception {
        List<Long> t = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            long s = System.nanoTime();
            java(v, args);
            t.add((System.nanoTime() - s) / 1_000_000);
        }
        t.sort(null);
        return t.get(4);
    }

    static final String PICK = """
            public class Pick {
                static Object sink;
                public static void main(String[] a) {
                    var n = new java.util.ArrayList<String>();
                    for (var b : java.lang.management.ManagementFactory.getGarbageCollectorMXBeans()) n.add(b.getName());
                    long t = System.nanoTime();
                    java.util.List<int[]> live = new java.util.ArrayList<>();
                    for (int i = 0; i < 3_000_000; i++) { sink = new int[16]; if (i % 100 == 0) live.add(new int[64]); }
                    System.out.println((n.contains("Copy") ? "Serial" : "G1") + " CPU=" + Runtime.getRuntime().availableProcessors() + " " + (System.nanoTime() - t) / 1_000_000);
                }
            }
            """;

    static void gcErgonomics() throws Exception {
        head("⑮ CPU 1개·작은 메모리에서 고르는 GC — 27(JEP 523)은 언제나 G1");
        for (String v : JDK.keySet()) {
            javac(v, "Pick", PICK);
            StringBuilder sb = new StringBuilder("JDK " + v + " CPU 1개 → ");
            sb.append(pick(v)).append(" | CPU 1개 + SerialGC → ").append(pick(v, "-XX:+UseSerialGC")).append(" | CPU 1개 + G1GC → ").append(pick(v, "-XX:+UseG1GC"));
            row(sb.toString());
        }
        System.out.println();
    }

    static String pick(String v, String... opts) throws Exception {
        List<Long> ms = new ArrayList<>();
        String gc = "";
        for (int i = 0; i < 7; i++) {
            List<String> args = new ArrayList<>(List.of("-Xmx256m", "-XX:ActiveProcessorCount=1"));
            args.addAll(List.of(opts));
            args.addAll(List.of("-cp", dir("Pick", v), "Pick"));
            String[] p = java(v, args.toArray(String[]::new)).first().split(" ");
            gc = p[0];
            ms.add(Long.parseLong(p[2]));
        }
        ms.sort(null);
        return gc + " " + ms.get(3) + "ms";
    }

    static void headers() throws Exception {
        head("⑯ 객체 크기 — 27(JEP 534)은 옵션 없이 압축 헤더");
        String src = """
                public class Sz {
                    record P(int x, int y) { }
                    static Object[] keep = new Object[100_000];
                    static final com.sun.management.ThreadMXBean T = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
                    static long measure(java.util.function.IntFunction<Object> f) {
                        for (int i = 0; i < keep.length; i++) keep[i] = f.apply(i);
                        long b = T.getCurrentThreadAllocatedBytes();
                        for (int i = 0; i < keep.length; i++) keep[i] = f.apply(i);
                        return Math.round((T.getCurrentThreadAllocatedBytes() - b) / (double) keep.length);
                    }
                    public static void main(String[] a) {
                        System.out.println("new Object() " + measure(i -> new Object()) + "B, record P(int, int) " + measure(i -> new P(i, i)) + "B, new Integer 상자 " + measure(i -> i + 1000) + "B");
                    }
                }
                """;
        for (String v : JDK.keySet()) {
            javac(v, "Sz", src);
            row("JDK " + v + " → " + java(v, "-Xint", "-cp", dir("Sz", v), "Sz").first());
        }
        row("JDK 27 -XX:-UseCompactObjectHeaders → " + java("27", "-Xint", "-XX:-UseCompactObjectHeaders", "-cp", dir("Sz", "27"), "Sz").text().replace("\n", " / "));
        System.out.println();
    }

    static void tlsGroups() throws Exception {
        head("⑰ TLS 1.3 기본 키 교환 그룹 — 27(JEP 527)");
        String src = """
                public class NG {
                    public static void main(String[] a) throws Exception {
                        System.out.println(java.util.List.of(javax.net.ssl.SSLContext.getDefault().getDefaultSSLParameters().getNamedGroups()));
                    }
                }
                """;
        for (String v : JDK.keySet()) {
            javac(v, "NG", src);
            row("JDK " + v + " → " + java(v, "-cp", dir("NG", v), "NG").first());
        }
        row("JDK 26 -Djdk.tls.namedGroups=X25519MLKEM768,x25519 → " + java("26", "-Djdk.tls.namedGroups=X25519MLKEM768,x25519", "-cp", dir("NG", "26"), "NG").first());
        row("JDK 27 -Djdk.tls.namedGroups=SecP256r1MLKEM768,SecP384r1MLKEM1024,x25519 → " + java("27", "-Djdk.tls.namedGroups=SecP256r1MLKEM768,SecP384r1MLKEM1024,x25519", "-cp", dir("NG", "27"), "NG").first());
        System.out.println();
    }

    static void jfrSecrets() throws Exception {
        head("⑱ JFR에 남는 비밀 — 27(JEP 536)은 가려서 기록");
        for (String v : JDK.keySet()) {
            javac(v, "Tiny", "public class Tiny { public static void main(String[] a) { System.out.println(\"ok\"); } }\n");
            row("JDK " + v + " 기본 → " + jfr(v));
        }
        for (String opt : List.of("redact-key=*customer*", "redact-key=+*customer*", "redact-key=none,redact-argument=none")) {
            row("JDK 27 -XX:FlightRecorderOptions:" + opt + " → " + jfr("27", "-XX:FlightRecorderOptions:" + opt));
        }
        System.out.println();
    }

    static String jfr(String v, String... opts) throws Exception {
        Path rec = W.resolve("r-" + v + ".jfr");
        Files.deleteIfExists(rec);
        List<String> cmd = new ArrayList<>(List.of(JDK.get(v).resolve("bin/java").toString(), "-Ddb.password=hunter2-fake", "-Dcustomer.id=C-1001"));
        cmd.addAll(List.of(opts));
        cmd.addAll(List.of("-XX:StartFlightRecording:filename=" + rec, "-cp", dir("Tiny", v), "Tiny", "--api-token", "tok-fake-123"));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        pb.environment().remove("_JAVA_OPTIONS");
        pb.environment().put("PAY_API_TOKEN", "env-fake-456");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        if (!Files.exists(rec)) return "기록 실패: " + out.strip();
        String dump = exec(List.of(JDK.get(v).resolve("bin/jfr").toString(), "print", "--events", "InitialSystemProperty,InitialEnvironmentVariable,JVMInformation", rec.toString())).text();
        String[] ls = dump.split("\n");
        String arg = "", java = "";
        Map<String, String> kv = new LinkedHashMap<>();
        for (int i = 0; i < ls.length; i++) {
            String l = ls[i].strip();
            if (l.startsWith("jvmArguments")) arg = l.replaceAll("^jvmArguments = \"(.*?) -XX:.*", "$1");
            if (l.startsWith("javaArguments")) java = l.replaceAll("^javaArguments = ", "").replace("\"", "");
            for (String k : List.of("db.password", "customer.id", "PAY_API_TOKEN")) if (l.equals("key = \"" + k + "\"")) kv.put(k, ls[i + 1].strip().replace("value = ", "").replace("\"", ""));
        }
        return "JVM 인자 " + arg + " | 속성·환경 변수 " + kv + " | 앱 인자 " + java;
    }

    static void lazyConstant() throws Exception {
        head("⑲ 25의 StableValue → 26·27의 LazyConstant (모두 미리보기)");
        String sv = """
                public class SV {
                    static final StableValue<String> CFG = StableValue.of();
                    public static void main(String[] a) { System.out.println(CFG.orElseSet(() -> "loaded")); }
                }
                """;
        String lc = """
                public class LC {
                    static int calls;
                    static final LazyConstant<String> CFG = LazyConstant.of(() -> { calls++; return "loaded"; });
                    static final java.util.List<Integer> SQ = java.util.List.ofLazy(5, i -> { calls++; return i * i; });
                    public static void main(String[] a) {
                        System.out.println("시작 때 계산 " + calls + "번, " + CFG.get() + " " + CFG.get() + " 계산 " + calls + "번, 목록에서 " + SQ.get(3) + " 하나 꺼낸 뒤 계산 " + calls + "번");
                    }
                }
                """;
        for (String v : JDK.keySet()) {
            Out s = javac(v, "SV", sv, "--release", v, "--enable-preview");
            Out l = javac(v, "LC", lc, "--release", v, "--enable-preview");
            row("JDK " + v + " StableValue 컴파일 " + (s.rc() == 0 ? "성공" : s.line("error")) + " | LazyConstant " + (l.rc() == 0 ? "성공 → " + java(v, "--enable-preview", "-cp", dir("LC", v), "LC").line("시작") : l.line("error")));
        }
        for (String v : List.of("26", "27")) {
            Out o = exec(List.of(JDK.get(v).resolve("bin/javap").toString(), "java.lang.LazyConstant"));
            row("JDK " + v + " LazyConstant의 메서드 → " + o.text().lines().filter(l -> l.contains("(")).map(l -> l.replaceAll(".* (\\w+)\\(.*", "$1")).toList());
            javac(v, "SL", "public class SL { public static void main(String[] a) { java.util.Set<String> s = java.util.Set.ofLazy(java.util.Set.of(\"a\", \"bb\"), x -> x.length() > 1); System.out.println(s.contains(\"a\") + \" \" + s.contains(\"bb\")); } }\n", "--release", v, "--enable-preview");
            Out so = java(v, "--enable-preview", "-cp", dir("SL", v), "SL");
            row("JDK " + v + " Set.ofLazy → " + (Files.exists(Path.of(dir("SL", v), "SL.class")) ? so.first() : "컴파일 오류(없는 메서드)"));
        }
        System.out.println();
    }

    static void smallChanges() throws Exception {
        head("⑳ 이름이 바뀌거나 사라진 옵션");
        for (String v : List.of("26", "27")) {
            row("JDK " + v + " -XX:InitiatingHeapOccupancyPercent=30 → " + brief(java(v, "-XX:InitiatingHeapOccupancyPercent=30", "-version"), "warning"));
            row("JDK " + v + " -XX:+UnlockExperimentalVMOptions -XX:+EnableJVMCI → " + brief(java(v, "-XX:+UnlockExperimentalVMOptions", "-XX:+EnableJVMCI", "-version"), "JVMCI"));
            Out f = java(v, "-XX:+PrintFlagsFinal", "-version");
            row("JDK " + v + " MinHeapFreeRatio/MaxHeapFreeRatio 기본 → " + num(f.line(" MinHeapFreeRatio ")) + "/" + num(f.line(" MaxHeapFreeRatio ")));
        }
    }

    static String num(String l) { return l.replaceAll(".*= *(\\d+).*", "$1"); }

    static String brief(Out o, String part) {
        String l = o.line(part);
        return l.equals("(없음)") ? "메시지 없이 실행(종료 코드 " + o.rc() + ")" : l + " (종료 코드 " + o.rc() + ")";
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
