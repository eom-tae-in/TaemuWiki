import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 28-04 JDK 소스 코드 읽는 법 실습.
 * 실행: java -Dstdout.encoding=UTF-8 SourceLab.java   (약 15초, work/는 끝나면 지워요)
 * JDK에 함께 오는 src.zip(없으면 ①~④는 건너뛰어요)과 JDK 도구(javap, -Xlog, PrintIntrinsics)로 JDK 소스를 둘러봐요.
 */
public class SourceLab {
    static final Path WORK = Path.of("work");
    static final Path HOME = Path.of(System.getProperty("java.home"));
    static final String JAVA = HOME.resolve("bin/java").toString();

    public static void main(String[] args) throws Exception {
        deleteWork();
        Files.createDirectories(WORK);
        try {
            Path zip = HOME.resolve("lib/src.zip");
            if (Files.exists(zip)) {
                try (ZipFile z = new ZipFile(zip.toFile())) {
                    Map<String, String> src = load(z);
                    map(zip, src);
                    classes(src);
                    markers(src);
                    messages(src);
                    intrinsics(src);
                }
            } else {
                System.out.println("src.zip이 없어요(" + zip + "). 배포판의 소스 패키지(예: openjdk-25-source)를 설치하면 ①~⑤를 볼 수 있어요.");
            }
            startup();
            bytecode();
        } finally {
            deleteWork();
        }
    }

    static Map<String, String> load(ZipFile z) throws IOException {
        Map<String, String> m = new TreeMap<>();
        for (ZipEntry e : z.stream().filter(e -> e.getName().endsWith(".java")).toList())
            m.put(e.getName(), new String(z.getInputStream(e).readAllBytes(), StandardCharsets.UTF_8));
        return m;
    }

    // ───────────── ① 지도 ─────────────
    static void map(Path zip, Map<String, String> src) throws IOException {
        System.out.printf("① src.zip 지도 (%s → %s, %,d KB)%n", zip, zip.toRealPath(), Files.size(zip.toRealPath()) >> 10);
        Map<String, long[]> mods = new TreeMap<>();
        for (var e : src.entrySet()) {
            long[] v = mods.computeIfAbsent(e.getKey().substring(0, e.getKey().indexOf('/')), k -> new long[2]);
            v[0]++;
            v[1] += e.getValue().lines().count();
        }
        long files = mods.values().stream().mapToLong(v -> v[0]).sum(), lines = mods.values().stream().mapToLong(v -> v[1]).sum();
        System.out.printf("  모듈 %d개 · .java 파일 %,d개 · %,d줄%n", mods.size(), files, lines);
        System.out.println("  줄 수가 많은 모듈: " + mods.entrySet().stream().sorted((a, b) -> Long.compare(b.getValue()[1], a.getValue()[1])).limit(6)
                .map(e -> String.format("%s %,d파일/%,d줄", e.getKey(), e.getValue()[0], e.getValue()[1])).collect(Collectors.joining(" · ")));
        Map<String, Long> pk = new TreeMap<>();
        for (var e : src.entrySet()) {
            if (!e.getKey().startsWith("java.base/")) continue;
            String[] p = e.getKey().split("/");
            String top = p.length > 3 ? p[1] + "." + p[2] + (p[1].equals("java") && p.length > 4 && p[2].equals("util") && p[3].equals("concurrent") ? ".concurrent" : "") : p[1];
            pk.merge(top, e.getValue().lines().count(), Long::sum);
        }
        System.out.println("  java.base 안에서 줄 수가 많은 묶음: " + pk.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(7)
                .map(e -> String.format("%s %,d", e.getKey(), e.getValue())).collect(Collectors.joining(" · ")));
    }

    // ───────────── ② 처음 읽을 클래스들 ─────────────
    static void classes(Map<String, String> src) {
        System.out.println("② 처음 읽기 좋은 클래스의 크기 — 줄 수 · 주석 줄 비율 · 공개 메서드 수 · \"Implementation notes\" 표시");
        String[] names = {"java/lang/Integer", "java/lang/String", "java/util/ArrayList", "java/util/HashMap", "java/lang/ThreadLocal",
                "java/util/concurrent/ConcurrentHashMap", "java/util/concurrent/locks/AbstractQueuedSynchronizer",
                "java/util/concurrent/ThreadPoolExecutor", "java/util/concurrent/CompletableFuture", "java/util/stream/ReferencePipeline"};
        Pattern pub = Pattern.compile("^\\s*public\\s+(?!class|interface|enum|record|abstract class|final class|static class|static final class|sealed)[^=;]*\\(", Pattern.MULTILINE);
        for (String n : names) {
            String s = src.get("java.base/" + n + ".java");
            if (s == null) continue;
            long total = s.lines().count();
            long comment = commentLines(s);
            Matcher m = pub.matcher(s);
            int pubs = 0;
            while (m.find()) pubs++;
            boolean notes = s.contains("Implementation notes") || s.contains("Implementation Notes") || s.contains("Overview:");
            System.out.printf("  %-56s %,6d줄 · 주석 %2d%% · public 메서드 약 %3d개%s%n", n.replace('/', '.'), total, comment * 100 / total, pubs, notes ? " · 구현 설명 있음" : "");
        }
    }

    static long commentLines(String s) {
        long c = 0;
        boolean block = false;
        for (String l : s.lines().toList()) {
            String t = l.strip();
            if (block) { c++; if (t.contains("*/")) block = false; continue; }
            if (t.startsWith("/*")) { c++; if (!t.contains("*/")) block = true; continue; }
            if (t.startsWith("//")) c++;
        }
        return c;
    }

    // ───────────── ③ 문서와 구현의 표지 ─────────────
    static void markers(Map<String, String> src) {
        System.out.println("③ java.base에서 표지(태그·어노테이션) 세기");
        Map<String, Pattern> marks = new LinkedHashMap<>();
        marks.put("@apiNote", Pattern.compile("@apiNote"));
        marks.put("@implSpec", Pattern.compile("@implSpec"));
        marks.put("@implNote", Pattern.compile("@implNote"));
        marks.put("@IntrinsicCandidate", Pattern.compile("@IntrinsicCandidate\\b"));
        marks.put("@ForceInline", Pattern.compile("@ForceInline\\b"));
        marks.put("@Stable", Pattern.compile("@Stable\\b"));
        marks.put("native 메서드", Pattern.compile("^\\s*(?:(?:public|protected|private|static|final|synchronized)\\s+)*native\\s+[\\w<>\\[\\], ?.]+\\s+\\w+\\s*\\(", Pattern.MULTILINE));
        Map<String, Integer> cnt = new LinkedHashMap<>();
        Map<String, Integer> since = new TreeMap<>(Comparator.comparingDouble(SourceLab::ver));
        Pattern sinceP = Pattern.compile("@since\\s+(?:JDK\\s*)?([0-9][0-9.]*)");
        for (var e : src.entrySet()) {
            if (!e.getKey().startsWith("java.base/")) continue;
            String s = e.getValue();
            for (var m : marks.entrySet()) {
                Matcher x = m.getValue().matcher(s);
                int k = 0;
                while (x.find()) k++;
                cnt.merge(m.getKey(), k, Integer::sum);
            }
            if (e.getKey().startsWith("java.base/java/")) {
                Matcher x = sinceP.matcher(s);
                while (x.find()) since.merge(norm(x.group(1)), 1, Integer::sum);
            }
        }
        System.out.println("  " + cnt.entrySet().stream().map(e -> e.getKey() + " " + String.format("%,d", e.getValue())).collect(Collectors.joining(" · ")));
        System.out.println("  java.* 패키지의 @since 태그 수(버전별): " + since.entrySet().stream().map(e -> e.getKey() + ":" + e.getValue()).collect(Collectors.joining(" ")));
    }

    static String norm(String v) {
        v = v.replaceAll("\\.$", "");
        if (v.startsWith("1.") && v.length() > 2) {
            String minor = v.substring(2).split("\\.")[0];
            int n = Integer.parseInt(minor);
            return n >= 5 ? String.valueOf(n) : "1." + n;
        }
        return v.split("\\.")[0].equals("1") ? "1.0" : v.split("\\.")[0];
    }

    static double ver(String v) { return v.startsWith("1.") ? Double.parseDouble("0." + v.substring(2)) : Double.parseDouble(v); }

    // ───────────── ④ 예외 메시지에서 소스로 ─────────────
    static void messages(Map<String, String> src) {
        System.out.println("④ 같은 메시지, 다른 출처 — 예외 메시지로 소스 찾기");
        record Case(String code, Runnable r) {}
        List<Case> cases = List.of(
                new Case("List.of(1, 2, 3).get(5)", () -> List.of(1, 2, 3).get(5)),
                new Case("new ArrayList<>(List.of(1, 2, 3)).get(5)", () -> new ArrayList<>(List.of(1, 2, 3)).get(5)),
                new Case("Arrays.asList(1, 2, 3).get(5)", () -> Arrays.asList(1, 2, 3).get(5)),
                new Case("int[] a = new int[3]; a[5] = 1", () -> { int[] a = new int[3]; a[idx()] = 1; }),
                new Case("\"abc\".charAt(5)", () -> "abc".charAt(idx())),
                new Case("Objects.checkIndex(5, 3)", () -> Objects.checkIndex(5, 3)));
        for (Case c : cases) {
            try {
                c.r.run();
            } catch (RuntimeException e) {
                StackTraceElement top = e.getStackTrace()[0];
                System.out.printf("  %-42s → %-32s \"%s\"  첫 스택 %s.%s%n", c.code, e.getClass().getSimpleName(), e.getMessage(),
                        top.getClassName().substring(top.getClassName().lastIndexOf('.') + 1), top.getMethodName());
            }
        }
        for (String needle : List.of("out of bounds for length", "Cannot invoke", "because", "Comparison method violates its general contract")) {
            String lit = needle.equals("because") ? "\" because \\\"" : needle;   // 도움말 NPE 형식: … because "<local1>" is null
            List<String> hits = src.entrySet().stream().filter(e -> needle.equals("because") ? e.getValue().contains("\" because \\\"") : e.getValue().contains(needle)).map(e -> e.getKey().substring(e.getKey().lastIndexOf('/') + 1)).toList();
            System.out.printf("  src.zip에서 \"%s\" 찾기 → %d개 파일 %s%n", lit, hits.size(), hits.size() > 6 ? hits.subList(0, 6) + "…" : hits);
        }
    }

    static int idx() { return 5; }

    // ───────────── ⑤ 인트린직: 자바 코드가 통째로 바뀌는 자리 ─────────────
    static void intrinsics(Map<String, String> src) throws Exception {
        System.out.println("⑤ JIT이 자바 구현 대신 CPU 명령으로 바꾼 메서드(-XX:+PrintIntrinsics)와 소스의 @IntrinsicCandidate");
        Path w = WORK.resolve("W.java");
        Files.writeString(w, """
                public class W {
                    public static void main(String[] a) {
                        long s = 0; int[] src = new int[64], dst = new int[64]; char[] cs = "hello".toCharArray();
                        for (int i = 0; i < 3_000_000; i++) {
                            s += Math.max(i, s >> 3);
                            System.arraycopy(src, 0, dst, 0, 64);
                            s += Integer.bitCount(i) + Long.numberOfTrailingZeros(i | 1);
                            s += Arrays.hashCode(dst) + Arrays.equals(src, dst) ? 1 : 0;
                        }
                        System.out.println(s > 0);
                    }
                }
                """.replace("Arrays.", "java.util.Arrays.").replace("s += java.util.Arrays.hashCode(dst) + java.util.Arrays.equals(src, dst) ? 1 : 0;", "s += java.util.Arrays.hashCode(dst) + (java.util.Arrays.equals(src, dst) ? 1 : 0);"));
        List<String> out = run(List.of(JAVA, "-XX:+UnlockDiagnosticVMOptions", "-XX:+PrintIntrinsics", w.toString()));
        Pattern p = Pattern.compile("([\\w.$]+)::(\\w+) \\(\\d+ bytes\\)\\s+\\(intrinsic");
        Map<String, Integer> seen = new TreeMap<>();
        for (String l : out) {
            Matcher m = p.matcher(l);
            if (m.find()) seen.merge(m.group(1) + "::" + m.group(2), 1, Integer::sum);
        }
        System.out.printf("  intrinsic으로 표시된 서로 다른 메서드 %d개(전체 %d줄): %s%n  그중 이 실험이 부른 것:%n", seen.size(), seen.values().stream().mapToInt(i -> i).sum(), seen.keySet());
        for (String k : List.of("java.lang.Math::max", "java.lang.System::arraycopy", "java.lang.Integer::bitCount", "java.lang.Long::numberOfTrailingZeros", "jdk.internal.util.ArraysSupport::vectorizedHashCode", "jdk.internal.util.ArraysSupport::vectorizedMismatch")) {
            String cls = k.substring(0, k.indexOf("::")), meth = k.substring(k.indexOf("::") + 2);
            String file = "java.base/" + cls.replace('.', '/') + ".java";
            String s = src.get(file);
            String mark = "?";
            if (s != null) {
                Matcher m = Pattern.compile("@IntrinsicCandidate\\s+(?:@\\w+\\s+)*(?:public |private |protected )?(?:static )?(?:final )?(?:native )?[\\w<>\\[\\]]+\\s+" + meth + "\\(").matcher(s);
                mark = m.find() ? "@IntrinsicCandidate 있음" : "표시 없음";
            }
            System.out.printf("    %-50s %s · 소스: %s%n", k, seen.containsKey(k) ? "intrinsic " + seen.get(k) + "번" : "이번엔 안 보임", mark);
        }
    }

    // ───────────── ⑥ 시작할 때 읽히는 JDK 클래스 ─────────────
    static void startup() throws Exception {
        System.out.println("⑥ Hello 한 줄을 찍는 동안 로딩되는 JDK 클래스(-Xlog:class+load)");
        Path h = WORK.resolve("Hello.java");
        Files.writeString(h, "public class Hello { public static void main(String[] a) { System.out.println(\"hi\"); } }");
        List<String> c = run(List.of(HOME.resolve("bin/javac").toString(), "-d", WORK.toString(), h.toString()));
        if (!c.isEmpty()) System.out.println("  javac: " + c);
        for (String share : List.of("-Xshare:auto", "-Xshare:off")) {
            long t = System.nanoTime();
            List<String> out = run(List.of(JAVA, share, "-Xlog:class+load=info", "-cp", WORK.toString(), "Hello"));
            long ms = (System.nanoTime() - t) / 1_000_000;
            List<String> loads = out.stream().filter(l -> l.contains("[class,load]")).toList();
            long shared = loads.stream().filter(l -> l.contains("shared objects file")).count();
            Map<String, Long> pk = loads.stream().map(l -> l.replaceAll(".*\\[class,load\\] (\\S+) .*", "$1"))
                    .map(n -> n.contains(".") ? n.substring(0, n.lastIndexOf('.')) : "(기본)").collect(Collectors.groupingBy(x -> x, Collectors.counting()));
            String top = pk.entrySet().stream().sorted(Map.Entry.<String, Long>comparingByValue().reversed()).limit(5).map(e -> e.getKey() + " " + e.getValue()).collect(Collectors.joining(", "));
            System.out.printf("  %-12s 클래스 %d개(CDS 보관소에서 %d개) · %,d ms · 많은 패키지 %s%n", share, loads.size(), shared, ms, top);
        }
    }

    // ───────────── ⑦ 소스와 바이트코드 맞춰 보기 ─────────────
    static void bytecode() {
        System.out.println("⑦ HashMap.hash()를 javap로 — 소스의 (h = key.hashCode()) ^ (h >>> 16)가 바이트코드로");
        StringWriter sw = new StringWriter();
        java.util.spi.ToolProvider.findFirst("javap").orElseThrow().run(new PrintWriter(sw), new PrintWriter(sw), "-c", "-p", "java.util.HashMap");
        List<String> lines = sw.toString().lines().toList();
        int i = 0;
        while (i < lines.size() && !lines.get(i).contains("static final int hash(java.lang.Object)")) i++;
        List<String> body = new ArrayList<>();
        for (int j = i; j < lines.size() && body.size() < 20; j++) {
            body.add(lines.get(j));
            if (lines.get(j).contains("ireturn")) break;
        }
        body.forEach(l -> System.out.println("  " + l.strip()));
    }

    static List<String> run(List<String> cmd) throws Exception {
        ProcessBuilder b = new ProcessBuilder(cmd).redirectErrorStream(true);
        b.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = b.start();
        List<String> out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).lines().toList();
        p.waitFor();
        return out;
    }

    static void deleteWork() throws IOException {
        if (!Files.exists(WORK)) return;
        try (Stream<Path> w = Files.walk(WORK)) {
            for (Path f : w.sorted(Comparator.reverseOrder()).toList()) Files.delete(f);
        }
    }
}
