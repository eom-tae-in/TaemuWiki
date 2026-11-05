import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.spi.ToolProvider;
import java.util.stream.Stream;

/**
 * 26-03 Spring은 자바의 어떤 기능으로 만들어졌나 — framework/(미니 컨테이너), starter/(자동 설정), app/(쇼핑 앱)을
 * work/에 컴파일하고, 클래스 경로를 바꿔 가며 자식 JVM으로 시나리오를 돌려요. 끝나면 work/를 지워요.
 */
public class SpringLab {
    static final Path W = Path.of("work");
    static final String JAVA = ProcessHandle.current().info().command().orElseThrow();
    static final ToolProvider JAVAC = ToolProvider.findFirst("javac").orElseThrow();

    public static void main(String[] args) throws Exception {
        clean();
        try {
            build();
            normal();
            scanWithoutLoading();
            autoConfig();
            cycle();
            scale();
        } finally {
            clean();
        }
    }

    // ---------- 빌드: 프레임워크 · 드라이버 · 스타터 · 앱을 따로 컴파일(각각 다른 jar라고 생각해요) ----------

    static void build() throws IOException {
        compile("framework", "framework", "");
        compile("fakedb", "fakedb", "");
        compile("starter", "starter", cp("framework"));
        copy("starter/META-INF/mini/auto-config.imports", "starter");
        compile("badstarter", "badstarter", cp("framework", "fakedb"));   // 컴파일할 때는 드라이버가 있었어요(optional 의존성)
        copy("badstarter/META-INF/mini/auto-config.imports", "badstarter");
        compile("app", "app", cp("framework", "starter"));
        Files.copy(Path.of("app/application.properties"), W.resolve("app/application.properties"));
        compile("extra/userds", "userds", cp("framework", "starter"));
        compile("extra/cycle", "cycle", cp("framework"));
    }

    static void compile(String srcDir, String out, String classpath) throws IOException {
        List<String> a = new ArrayList<>(List.of("-d", W.resolve(out).toString()));
        if (!classpath.isEmpty()) a.addAll(List.of("-cp", classpath));
        try (Stream<Path> s = Files.walk(Path.of(srcDir))) {
            s.filter(p -> p.toString().endsWith(".java")).sorted().forEach(p -> a.add(p.toString()));
        }
        int rc = JAVAC.run(System.out, System.err, a.toArray(String[]::new));
        if (rc != 0) throw new IllegalStateException("javac 실패: " + srcDir);
    }

    static void copy(String file, String srcRoot) throws IOException {
        Path rel = Path.of(srcRoot).relativize(Path.of(file));
        Path to = W.resolve(srcRoot).resolve(rel);
        Files.createDirectories(to.getParent());
        Files.copy(Path.of(file), to);
    }

    static String cp(String... parts) {
        List<String> l = new ArrayList<>();
        for (String p : parts) l.add(W.resolve(p).toString());
        return String.join(java.io.File.pathSeparator, l);
    }

    // ---------- ① 정상 시작 ----------

    static void normal() throws Exception {
        System.out.println("① 정상 시작 — 클래스 경로: framework + starter + fakedb(드라이버) + app");
        print(run(List.of(), cp("framework", "starter", "fakedb", "app"), "shop.ShopApp"));
        System.out.println();
    }

    // ---------- ② 스캔은 클래스를 로딩하지 않아요 ----------

    static void scanWithoutLoading() throws Exception {
        System.out.println("② 스캔 방식 비교 — -Xlog:class+load로 shop 패키지 클래스 중 실제로 로딩된 것을 세요(shop 클래스 파일 12개)");
        for (String mode : List.of("file", "load")) {
            List<String> opts = new ArrayList<>(List.of("-Xlog:class+load=info"));
            if (mode.equals("load")) opts.add("-Dmini.scan=load");
            List<String> out = run(opts, cp("framework", "starter", "fakedb", "app"), "shop.ShopApp");
            List<String> loaded = out.stream().filter(l -> l.contains("[class,load] shop."))
                    .map(l -> l.replaceAll(".*\\[class,load\\] (\\S+).*", "$1")).toList();
            boolean unusedInit = out.stream().anyMatch(l -> l.contains("Unused 초기화!"));
            System.out.printf("  %-36s 로딩된 shop 클래스 %2d개 | Unused 로딩? %-5s | Unused의 static 블록 실행? %s%n",
                    mode.equals("file") ? "클래스 파일만 읽기(ClassFile API)" : "비교: 전부 Class.forName(이름, false)",
                    loaded.size(), loaded.contains("shop.Unused"), unusedInit);
        }
        System.out.println();
    }

    // ---------- ③ 자동 설정과 조건 ----------

    static void autoConfig() throws Exception {
        System.out.println("③ 자동 설정 — 같은 앱, 클래스 경로와 설정만 바꿔요");
        System.out.println("  [B] 드라이버(fakedb)를 빼면");
        print(grep(run(List.of(), cp("framework", "starter", "app"), "shop.ShopApp"), "[조건]", "시작 실패"));
        System.out.println("  [C] 사용자가 DataSource를 직접 정의하면(extra/userds 추가)");
        print(grep(run(List.of(), cp("framework", "starter", "fakedb", "app", "userds"), "shop.ShopApp"), "[조건]", "DataSource ="));
        System.out.println("  [D] application.properties는 mini.cache.enabled=true인데 -Dmini.cache.enabled=false로 실행하면");
        print(grep(run(List.of("-Dmini.cache.enabled=false"), cp("framework", "starter", "fakedb", "app"), "shop.ShopApp"), "[조건]", "캐시 빈"));
        System.out.println("  [E] 조건을 메서드에만 단 스타터(badstarter)를 넣고 드라이버를 빼면");
        print(grep(run(List.of(), cp("framework", "starter", "badstarter", "app"), "shop.ShopApp"), "[조건] Driver", "시작 실패"));
        System.out.println();
    }

    // ---------- ④ 순환 참조 ----------

    static void cycle() throws Exception {
        System.out.println("④ 생성자 주입 순환 — Alpha(Beta) · Beta(Gamma) · Gamma(Alpha)를 추가하면");
        print(grep(run(List.of(), cp("framework", "starter", "fakedb", "app", "cycle"), "shop.ShopApp"), "시작 실패"));
        System.out.println();
    }

    // ---------- ⑤ 규모: 클래스가 많아지면 시작 시간이 어디서 늘어나나 ----------

    static final Pattern BOOT = Pattern.compile("스캔 ([\\d.]+) ms · 등록\\(클래스 로딩·조건\\) ([\\d.]+) ms · 생성\\(주입\\) ([\\d.]+) ms · 합계 ([\\d.]+) ms");

    static void scale() throws Exception {
        System.out.println("⑤ 규모 — 클래스 N개(절반은 @Component 빈, 절반은 애너테이션 없는 DTO), 모드마다 3번 중 최솟값");
        for (int n : new int[] {200, 2000}) {
            generate(n);
            for (String mode : List.of("file", "load")) {
                double[] best = {Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE};
                long bestWall = Long.MAX_VALUE;
                for (int i = 0; i < 3; i++) {
                    List<String> opts = mode.equals("load") ? List.of("-Dmini.scan=load") : List.of();
                    long t0 = System.nanoTime();
                    List<String> out = run(opts, cp("framework", "gen-" + n), "gen.ManyApp");
                    bestWall = Math.min(bestWall, (System.nanoTime() - t0) / 1_000_000);
                    Matcher m = out.stream().map(BOOT::matcher).filter(Matcher::find).findFirst()
                            .orElseThrow(() -> new IllegalStateException(String.join("\n", out)));
                    for (int k = 0; k < 4; k++) best[k] = Math.min(best[k], Double.parseDouble(m.group(k + 1)));
                }
                System.out.printf("  N=%4d %-22s 스캔 %6.1f ms · 등록 %6.1f ms · 생성 %6.1f ms · 컨테이너 합계 %6.1f ms | 프로세스 %5d ms%n",
                        n, mode.equals("file") ? "클래스 파일 읽기" : "전부 로딩해서 확인", best[0], best[1], best[2], best[3], bestWall);
            }
        }
    }

    static void generate(int n) throws IOException {
        Path src = W.resolve("gen-src-" + n + "/gen");
        Files.createDirectories(src);
        Files.writeString(src.resolve("ManyApp.java"), "package gen; public class ManyApp { public static void main(String[] a) { mini.Boot.run(ManyApp.class); } }");
        for (int i = 0; i < n; i++) {
            String body;
            if (i % 2 == 1) {
                body = "package gen; public record Dto" + i + "(int id, String name) { }";
            } else if (i == 0) {
                body = "package gen; @mini.Annotations.Component public class B0 { public B0() { } }";
            } else {
                int parent = ((i / 2 - 1) / 2) * 2;
                body = "package gen; @mini.Annotations.Component public class B" + i + " { public B" + i + "(B" + parent + " p) { } }";
            }
            Files.writeString(src.resolve((i % 2 == 1 ? "Dto" : "B") + i + ".java"), body);
        }
        compile(W.resolve("gen-src-" + n).toString(), "gen-" + n, cp("framework"));
    }

    // ---------- 도우미 ----------

    static List<String> run(List<String> opts, String classpath, String main) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dstdout.encoding=UTF-8"));
        cmd.addAll(opts);
        cmd.addAll(List.of("-cp", classpath, main));
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        pb.environment().remove("JAVA_TOOL_OPTIONS");
        Process p = pb.start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out.lines().filter(l -> !l.startsWith("Picked up")).toList();
    }

    static List<String> grep(List<String> lines, String... keys) {
        return lines.stream().filter(l -> Stream.of(keys).anyMatch(l::contains)).toList();
    }

    static void print(List<String> lines) {
        for (String l : lines) System.out.println("    " + l);
    }

    static void clean() throws IOException {
        if (!Files.exists(W)) return;
        try (Stream<Path> s = Files.walk(W)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
