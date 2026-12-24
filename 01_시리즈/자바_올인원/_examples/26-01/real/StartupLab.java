import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 26-01 ③ 같은 /hello 하나를 네 가지로 만들고 시작 시간을 재요.
 * 준비: (cd quarkus && mvn -q package) ; (cd micronaut && mvn -q package) ; (cd ../../26-04/real && mvn -q package && java -Djarmode=tools -jar build/app.jar extract --destination build/extracted)
 * 실행: java -Dstdout.encoding=UTF-8 StartupLab.java
 */
public class StartupLab {
    static final String JAVA = System.getProperty("java.home") + "/bin/java", SEP = java.io.File.pathSeparator;
    static final int RUNS = 5, PORT = 18080;
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    record App(String name, List<String> args) {}
    record Result(long ms, long rssMb, String classes, String body) {}

    public static void main(String[] a) throws Exception {
        Path work = Files.createDirectories(Path.of("build"));
        run("javac", "-d", "build/plain", "Plain.java");
        run("jar", "--create", "--file", "build/plain.jar", "-C", "build/plain", ".");
        List<App> apps = List.of(
                new App("JDK HttpServer        ", List.of("-Dport=" + PORT, "-cp", "build/plain.jar", "Plain")),
                new App("Quarkus 4.0.2         ", List.of("-Dquarkus.http.port=" + PORT, "-jar", "quarkus/build/quarkus-app/quarkus-run.jar")),
                new App("Micronaut 5.2.11      ", List.of("-Dmicronaut.server.port=" + PORT, "-cp", "micronaut/build/app.jar" + SEP + "micronaut/build/lib/*", "boot.App")),
                new App("Spring Boot 4.2.1     ", List.of("-Dserver.port=" + PORT, "-jar", "../../26-04/real/build/extracted/app.jar")));
        System.out.println("③ 같은 /hello 하나 — 프로세스 시작부터 첫 응답까지(" + RUNS + "번의 최소~최대), 첫 응답 뒤 메모리(RSS)");
        for (App app : apps) {
            Path cache = work.resolve(app.name.strip().replace(' ', '-') + ".aot");
            show(app.name + "기본     ", app.args, List.of());
            measure(app.args, List.of("-XX:AOTCacheOutput=" + cache, "-Xlog:aot*=off", "-Xlog:cds*=off"));                   // 훈련 실행 한 번
            show(app.name + "AOT 캐시 ", app.args, List.of("-XX:AOTCache=" + cache));
        }
        System.exit(0);
    }

    static void show(String name, List<String> args, List<String> opts) throws Exception {
        long min = Long.MAX_VALUE, max = 0;
        Result r = null;
        for (int i = 0; i < RUNS; i++) { r = measure(args, opts); min = Math.min(min, r.ms); max = Math.max(max, r.ms); }
        System.out.printf("  %s 첫 응답 %,5d~%,5d ms | RSS %3d MB | 로딩된 클래스 %s개 | %s%n", name, min, max, r.rssMb, r.classes, r.body);
    }

    static Result measure(List<String> args, List<String> opts) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA));
        cmd.addAll(opts);
        cmd.addAll(args);
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(Path.of("build/last.log").toFile()).start();
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://localhost:" + PORT + "/hello")).build();
            while (true) {
                if (!p.isAlive()) throw new IllegalStateException("앱이 끝나 버렸어요: " + Files.readString(Path.of("build/last.log")));
                try {
                    HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                    if (r.statusCode() == 200) {
                        long ms = (System.nanoTime() - t) / 1_000_000;
                        return new Result(ms, rss(p.pid()), classes(p.pid()), r.body().replaceAll(".*\"thread\":\"(.*)\"}", "$1").replaceAll("Thread\\[#\\d+,", "").replaceAll("VirtualThread\\[.*", "가상 스레드"));
                    }
                } catch (java.io.IOException e) { /* 아직 포트가 안 열림 */ }
                Thread.sleep(2);
            }
        } finally {
            p.destroy();                                                    // SIGTERM: 훈련 실행이면 이때 캐시를 만들어요
            if (!p.waitFor(60, TimeUnit.SECONDS)) p.destroyForcibly();
        }
    }

    static long rss(long pid) throws Exception {
        for (String l : Files.readAllLines(Path.of("/proc/" + pid + "/status"))) if (l.startsWith("VmRSS")) return Long.parseLong(l.replaceAll("\\D", "")) / 1024;
        return -1;
    }

    static String classes(long pid) throws Exception { return run("jstat", "-class", "" + pid).strip().lines().toList().getLast().strip().split("\\s+")[0]; }

    static String run(String tool, String... args) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA.replaceAll("java$", tool)));
        cmd.addAll(List.of(args));
        Process p = new ProcessBuilder(cmd).start();
        String out = new String(p.getInputStream().readAllBytes(), "UTF-8");
        if (p.waitFor() != 0) throw new IllegalStateException(cmd + " 실패");
        return out;
    }
}
