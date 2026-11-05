import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;
import java.util.zip.*;

/**
 * 20-07 Gradle 핵심 — 설치된 Gradle(오프라인)과 파일 저장소로
 *   ① 태스크 그래프(--dry-run)   ② 증분 빌드: UP-TO-DATE와 컴파일 회피(ABI)   ③ implementation vs api
 *   ④ 버전 충돌: 가장 높은 것, dependencyInsight, strictly, failOnVersionConflict   ⑤ 빌드 캐시   ⑥ 구성 캐시
 *   java -Dstdout.encoding=UTF-8 GradleLab.java      (Gradle은 PATH의 gradle, 데몬은 끝에 멈춤)
 */
public class GradleLab {
    static final Path W = Path.of("work").toAbsolutePath();
    static final String GRADLE = "gradle";

    public static void main(String[] a) throws Exception {
        clean(W);
        repo();
        project();
        taskGraph();
        incremental();
        apiVsImplementation();
        conflicts();
        buildCache();
        configurationCache();
        gradle(false, "--stop");
    }

    // ── 파일 저장소 ────────────────────────────────────────
    static void repo() throws Exception {
        publish("money", "1.0", List.of());
        publish("money", "2.0", List.of());
        publish("lib-a", "1.0", List.of("money:1.0"));
        publish("lib-c", "1.0", List.of("money:2.0"));
        publish("lib-b", "1.0", List.of("lib-c:1.0"));
    }
    static void publish(String a, String v, List<String> deps) throws IOException {
        Path d = W.resolve("repo/com/acme/" + a + "/" + v);
        Files.createDirectories(d);
        String ds = deps.stream().map(x -> "<dependency><groupId>com.acme</groupId><artifactId>" + x.split(":")[0] + "</artifactId><version>" + x.split(":")[1]
                + "</version></dependency>").collect(Collectors.joining());
        Files.writeString(d.resolve(a + "-" + v + ".pom"), "<project><modelVersion>4.0.0</modelVersion><groupId>com.acme</groupId><artifactId>" + a
                + "</artifactId><version>" + v + "</version><dependencies>" + ds + "</dependencies></project>");
        try (ZipOutputStream z = new ZipOutputStream(Files.newOutputStream(d.resolve(a + "-" + v + ".jar")))) { z.putNextEntry(new ZipEntry("META-INF/")); }
    }

    // ── 프로젝트 ───────────────────────────────────────────
    static void project() throws IOException {
        write("settings.gradle.kts", """
                rootProject.name = "shop"
                include("api", "core", "app")
                dependencyResolutionManagement {
                    repositories { maven { url = uri("repo") } }        // 파일 저장소(오프라인)
                }
                """);
        write("gradle/libs.versions.toml", """
                [versions]
                money = "1.0"

                [libraries]
                lib-a = "com.acme:lib-a:1.0"
                lib-b = "com.acme:lib-b:1.0"
                money = { module = "com.acme:money", version.ref = "money" }
                """);
        write("api/build.gradle.kts", "plugins { `java-library` }\n");
        write("api/src/main/java/api/Item.java", "package api;\npublic record Item(String name, int price) {\n    private static int vat(int p) { return p / 10; }\n    public int withVat() { return price + vat(price); }\n}\n");
        write("core/build.gradle.kts", "plugins { `java-library` }\ndependencies {\n    api(project(\":api\"))\n}\n");
        write("core/src/main/java/core/Cart.java", "package core;\nimport api.Item;\nimport java.util.*;\npublic class Cart {\n    private final List<Item> items = new ArrayList<>();\n    public Cart add(Item i) { items.add(i); return this; }\n    public int total() { return items.stream().mapToInt(Item::withVat).sum(); }\n}\n");
        write("app/build.gradle.kts", """
                plugins { application }
                dependencies {
                    implementation(project(":core"))
                    implementation(libs.lib.a)
                    implementation(libs.lib.b)
                }
                application {
                    mainClass = "app.Main"
                    applicationDefaultJvmArgs = listOf("-Dstdout.encoding=UTF-8")
                }
                """);
        write("app/src/main/java/app/Main.java", "package app;\nimport api.Item;\nimport core.Cart;\npublic class Main {\n    public static void main(String[] a) {\n        System.out.println(\"합계 \" + new Cart().add(new Item(\"책\", 12000)).total());\n    }\n}\n");
    }

    // ── ① 태스크 그래프 ────────────────────────────────────
    static void taskGraph() throws Exception {
        System.out.println("① 태스크 그래프 — gradle :app:build --dry-run");
        Result r = gradle(true, ":app:build", "--dry-run");
        List<String> tasks = r.out.lines().filter(l -> l.startsWith(":")).map(l -> l.replace(" SKIPPED", "")).toList();
        System.out.println("   실행될 태스크 " + tasks.size() + "개 (첫 실행: 데몬·스크립트 컴파일 포함 " + r.ms / 1000 + " s)");
        for (int i = 0; i < tasks.size(); i += 6) System.out.println("     " + String.join("  ", tasks.subList(i, Math.min(i + 6, tasks.size()))));
    }

    // ── ② 증분 빌드 ────────────────────────────────────────
    static void incremental() throws Exception {
        System.out.println("\n② 증분 빌드 — compileJava 결과만 보기");
        outcome("1회차 :app:run (처음)", gradle(true, ":app:run"));
        outcome("2회차 바뀐 것 없음", gradle(true, ":app:run"));
        replace("api/src/main/java/api/Item.java", "return p / 10;", "return p * 10 / 100;");          // private 메서드 몸통만
        outcome("3회차 api의 private 메서드 몸통만 바꿈", gradle(true, ":app:run"));
        replace("api/src/main/java/api/Item.java", "    public int withVat()", "    public String label() { return name + \" \" + price; }\n    public int withVat()");
        outcome("4회차 api에 public 메서드 추가 (ABI 바뀜)", gradle(true, ":app:run"));
    }
    static final Pattern TASK = Pattern.compile("^> Task (:\\S+:compileJava)( (UP-TO-DATE|FROM-CACHE|NO-SOURCE|SKIPPED))?$");
    static void outcome(String label, Result r) {
        List<String> parts = new ArrayList<>();
        for (String l : r.out.lines().toList()) {
            Matcher m = TASK.matcher(l);
            if (m.find()) parts.add(m.group(1).replace(":compileJava", "") + " " + (m.group(3) == null ? "실행" : m.group(3)));
        }
        String run = r.out.lines().filter(l -> l.startsWith("합계")).findFirst().orElse("");
        String summary = r.out.lines().filter(l -> l.contains("actionable task")).findFirst().orElse("");
        System.out.printf("   %-38s %s · %s · %s · %d ms%n", label, parts, run, summary, r.ms);
    }

    // ── ③ implementation vs api ───────────────────────────
    static void apiVsImplementation() throws Exception {
        System.out.println("\n③ core가 api 모듈을 implementation으로 바꾸면 (app은 api.Item을 직접 씀)");
        replace("core/build.gradle.kts", "api(project(\":api\"))", "implementation(project(\":api\"))");
        Result r = gradle(true, ":app:compileJava");
        r.out.lines().filter(l -> l.contains("error:") || l.contains("BUILD")).limit(3).forEach(l -> System.out.println("     " + l.replace(W.toString() + "/", "")));
        System.out.println("   app의 컴파일 클래스 경로 / 실행 클래스 경로에 api가 있나:");
        for (String conf : List.of("compileClasspath", "runtimeClasspath")) {
            Result d = gradle(true, ":app:dependencies", "--configuration", conf);
            System.out.println("     " + conf + " → " + d.out.lines().filter(l -> l.contains("project :")).map(String::strip).toList());
        }
        replace("core/build.gradle.kts", "implementation(project(\":api\"))", "api(project(\":api\"))");
        Result ok = gradle(true, ":app:compileJava");
        System.out.println("   다시 api(...)로 → " + ok.out.lines().filter(l -> l.contains("BUILD")).findFirst().orElse(""));
    }

    // ── ④ 버전 충돌 ────────────────────────────────────────
    static void conflicts() throws Exception {
        System.out.println("\n④ 버전 충돌 — lib-a(→money 1.0), lib-b(→lib-c→money 2.0)  (Maven이면 1.0, 20-06)");
        Result d = gradle(true, ":app:dependencies", "--configuration", "runtimeClasspath");
        d.out.lines().filter(l -> l.contains("com.acme") || l.contains("project :")).forEach(l -> System.out.println("     " + l));
        Result ins = gradle(true, ":app:dependencyInsight", "--dependency", "money", "--configuration", "runtimeClasspath");
        System.out.println("   dependencyInsight --dependency money:");
        ins.out.lines().filter(l -> l.startsWith("com.acme:money") || l.contains("Selection reasons") || l.strip().startsWith("- "))
                .distinct().limit(6).forEach(l -> System.out.println("     | " + l));
        replace("app/build.gradle.kts", "    implementation(libs.lib.b)\n", "    implementation(libs.lib.b)\n    implementation(libs.money) { version { strictly(\"1.0\") } }\n");
        Result st = gradle(true, ":app:dependencies", "--configuration", "runtimeClasspath");
        System.out.println("   money를 strictly(\"1.0\")로:");
        st.out.lines().filter(l -> l.contains("money")).forEach(l -> System.out.println("     " + l));
        replace("app/build.gradle.kts", "    implementation(libs.money) { version { strictly(\"1.0\") } }\n", "");
        Files.writeString(W.resolve("app/build.gradle.kts"), Files.readString(W.resolve("app/build.gradle.kts")) + "configurations.all { resolutionStrategy.failOnVersionConflict() }\n");
        Result f = gradle(true, ":app:compileJava");
        System.out.println("   failOnVersionConflict() 후 :app:compileJava:");
        f.out.lines().filter(l -> l.contains("onflict") || l.contains("between versions") || l.contains("BUILD")).distinct().limit(5).forEach(l -> System.out.println("     " + l.strip()));
        replace("app/build.gradle.kts", "configurations.all { resolutionStrategy.failOnVersionConflict() }\n", "");
    }

    // ── ⑤ 빌드 캐시 ────────────────────────────────────────
    static void buildCache() throws Exception {
        System.out.println("\n⑤ 빌드 캐시 — clean 뒤 다시 빌드");
        outcome("clean build --build-cache (1)", gradle(true, "clean", ":app:jar", "--build-cache"));
        outcome("clean build --build-cache (2)", gradle(true, "clean", ":app:jar", "--build-cache"));
        outcome("clean build (캐시 없이)", gradle(true, "clean", ":app:jar"));
    }

    // ── ⑥ 구성 캐시 ────────────────────────────────────────
    static void configurationCache() throws Exception {
        System.out.println("\n⑥ 구성 캐시 — 바뀐 것 없는 :app:jar");
        for (int i = 1; i <= 3; i++) {
            Result r = gradle(true, ":app:jar", "--configuration-cache");
            System.out.printf("   %d회차 %-44s %d ms%n", i, r.out.lines().filter(l -> l.startsWith("Configuration cache")).findFirst().orElse(""), r.ms);
        }
        Result r = gradle(true, ":app:jar");
        System.out.printf("   (구성 캐시 없이) %-36s %d ms%n", "", r.ms);
    }

    // ── 도우미 ─────────────────────────────────────────────
    record Result(String out, long ms) {}
    static Result gradle(boolean offline, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(GRADLE, "--console=plain"));
        if (offline) cmd.add("--offline");
        cmd.addAll(List.of(args));
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).directory(W.toFile()).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return new Result(out.lines().filter(l -> !l.startsWith("Picked up")).collect(Collectors.joining("\n")), (System.nanoTime() - t) / 1_000_000);
    }
    static void write(String rel, String c) throws IOException { Path p = W.resolve(rel); Files.createDirectories(p.getParent()); Files.writeString(p, c); }
    static void replace(String rel, String from, String to) throws IOException {
        Path p = W.resolve(rel);
        String s = Files.readString(p);
        if (!s.contains(from)) throw new IllegalStateException(rel + ": " + from);
        Files.writeString(p, s.replace(from, to));
    }
    static void clean(Path d) throws IOException {
        if (Files.exists(d)) try (Stream<Path> s = Files.walk(d)) { for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(p); }
        Files.createDirectories(d);
    }
}
