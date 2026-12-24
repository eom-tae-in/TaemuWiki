import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 26-04 ⑤⑥ 진짜 Spring Boot 앱 하나를 여러 방식으로 시작해요(리눅스).
 * 준비 ① mvn -q package && java -Djarmode=tools -jar build/app.jar extract --destination build/extracted
 * 준비 ② build/native/app-native — GraalVM native-image로 만든 실행 파일(build-native.sh)
 * 실행: java -Dstdout.encoding=UTF-8 StartLab.java [CRaC를 지원하는 JDK 폴더]     없는 준비물은 건너뛰어요.
 */
public class StartLab {
    static final String JAVA = System.getProperty("java.home") + "/bin/java", BOOT = "build/extracted/app.jar";
    static final int RUNS = 3, PORT = 18080, WARM = 3000;
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final HttpRequest HELLO = HttpRequest.newBuilder(URI.create("http://localhost:" + PORT + "/hello")).build();
    static final Path LOG = Path.of("build/last.log");

    public static void main(String[] a) throws Exception {
        String port = "-Dserver.port=" + PORT, quiet = "-Xlog:aot*=off", quiet2 = "-Xlog:cds*=off";
        System.out.println("⑤ 같은 Spring Boot 4.2.1 앱 — 첫 응답까지, 그 뒤 요청 300개를 차례로 보낸 시간, 메모리(" + RUNS + "번의 최소~최대)");
        show("그대로: java -jar app.jar            ", List.of(JAVA, port, "-jar", "build/app.jar"));
        show("jar 풀어 두기(jarmode=tools extract) ", List.of(JAVA, port, "-jar", BOOT));
        show(" + Spring AOT                       ", List.of(JAVA, port, "-Dspring.aot.enabled=true", "-jar", BOOT));

        exec(List.of(JAVA, "-XX:AOTCacheOutput=build/refresh.aot", quiet, quiet2, "-Dspring.context.exit=onRefresh", port, "-jar", BOOT));
        show(" + AOT 캐시(훈련: onRefresh)         ", List.of(JAVA, "-XX:AOTCache=build/refresh.aot", port, "-jar", BOOT));
        train(List.of(JAVA, "-XX:AOTCacheOutput=build/full.aot", quiet, quiet2, port, "-jar", BOOT));
        show(" + AOT 캐시(훈련: 요청 " + WARM + "개)      ", List.of(JAVA, "-XX:AOTCache=build/full.aot", port, "-jar", BOOT));
        train(List.of(JAVA, "-XX:AOTCacheOutput=build/both.aot", quiet, quiet2, port, "-Dspring.aot.enabled=true", "-jar", BOOT));
        show(" + AOT 캐시(요청 " + WARM + "개) + Spring AOT", List.of(JAVA, "-XX:AOTCache=build/both.aot", port, "-Dspring.aot.enabled=true", "-jar", BOOT));

        if (Files.exists(Path.of("build/native/app-native"))) show("네이티브 이미지                      ", List.of("build/native/app-native", "--server.port=" + PORT));
        if (a.length > 0) crac(a[0] + "/bin/", port);
        System.out.printf("  파일 크기: app.jar %d MB, AOT 캐시 %d MB(onRefresh)·%d MB(요청까지), 네이티브 실행 파일 %d MB, CRaC 체크포인트 %d MB%n", mb("build/app.jar"), mb("build/refresh.aot"), mb("build/full.aot"), mb("build/native/app-native"), mb("build/cr-warm/core.img"));
        virtual(port);
        System.exit(0);
    }

    static void crac(String bin, String port) throws Exception {
        for (String d : new String[] {"build/cr-refresh", "build/cr-warm"}) clear(Path.of(d));
        exec(List.of(bin + "java", "-XX:CRaCEngine=warp", "-XX:CRaCCheckpointTo=build/cr-refresh", "-Dspring.context.checkpoint=onRefresh", port, "-jar", BOOT));
        show("CRaC 복원(체크포인트: onRefresh)     ", List.of(bin + "java", "-XX:CRaCEngine=warp", "-XX:CRaCRestoreFrom=build/cr-refresh"));
        Process p = start(List.of(bin + "java", "-XX:CRaCEngine=warp", "-XX:CRaCCheckpointTo=build/cr-warm", port, "-jar", BOOT));
        firstResponse(p);
        hello(WARM);
        exec(List.of(bin + "jcmd", "" + p.pid(), "JDK.checkpoint"));                   // 예열이 끝난 뒤 밖에서 체크포인트
        p.waitFor(20, TimeUnit.SECONDS);
        show("CRaC 복원(체크포인트: 요청 " + WARM + "개 뒤)", List.of(bin + "java", "-XX:CRaCEngine=warp", "-XX:CRaCRestoreFrom=build/cr-warm"));
    }

    static void virtual(String port) throws Exception {
        System.out.println("\n⑥ 스프링 부트의 가상 스레드 스위치");
        for (String v : new String[] {"false", "true"}) {
            Process p = start(List.of(JAVA, port, "-Dspring.threads.virtual.enabled=" + v, "-jar", BOOT));
            try { firstResponse(p); System.out.println("  spring.threads.virtual.enabled=" + v + " → " + HTTP.send(HELLO, HttpResponse.BodyHandlers.ofString()).body().replaceAll(".*\"thread\":\"(.*)\"}", "$1")); }
            finally { stop(p); }
        }
        System.out.println("  웹 서버 없이 @Scheduled(0.3초마다)만 있는 앱을 4초 지켜보기");
        for (String[] o : new String[][] {{"false", "false"}, {"true", "false"}, {"true", "true"}}) {
            Process p = start(List.of(JAVA, "-Dlab.schedule=true", "-Dspring.main.web-application-type=none", "-Dspring.threads.virtual.enabled=" + o[0], "-Dspring.main.keep-alive=" + o[1], "-jar", BOOT));
            boolean ended = p.waitFor(4, TimeUnit.SECONDS);
            stop(p);
            List<String> ticks = Files.readAllLines(LOG).stream().filter(l -> l.startsWith("tick")).toList();
            System.out.println("    virtual=" + o[0] + ", keep-alive=" + o[1] + " → " + (ended ? "앱이 스스로 끝남(종료 코드 " + p.exitValue() + ")" : "계속 실행 중") + ", tick " + (ticks.size() > 1 ? "여러 번" : ticks.size() + "번") + (ticks.isEmpty() ? "" : " — " + ticks.getFirst().substring(5)));
        }
    }

    // ---- 도구 ----
    static void show(String name, List<String> cmd) throws Exception {
        List<Long> first = new ArrayList<>(), next = new ArrayList<>(), rss = new ArrayList<>();
        for (int i = 0; i < RUNS; i++) {
            Process p = start(cmd);
            try { first.add(firstResponse(p)); long t = System.nanoTime(); hello(300); next.add((System.nanoTime() - t) / 1_000_000); rss.add(rss(p.pid())); }
            finally { stop(p); }
        }
        System.out.printf("  %s 첫 응답 %13s ms | 다음 300개 %9s ms | RSS %s MB%n", name, range(first), range(next), range(rss));
    }

    static String range(List<Long> l) { l.sort(null); return "%,d~%,d".formatted(l.getFirst(), l.getLast()); }

    static void train(List<String> cmd) throws Exception { Process p = start(cmd); firstResponse(p); hello(WARM); stop(p); }

    static Process start(List<String> cmd) throws Exception { T0 = System.nanoTime(); return new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(LOG.toFile()).start(); }
    static long T0;

    static long firstResponse(Process p) throws Exception {
        while (true) {
            if (!p.isAlive()) throw new IllegalStateException("앱이 끝나 버렸어요: " + Files.readString(LOG));
            try { if (HTTP.send(HELLO, HttpResponse.BodyHandlers.ofString()).statusCode() == 200) return (System.nanoTime() - T0) / 1_000_000; }
            catch (java.io.IOException e) { Thread.sleep(2); }                          // 아직 포트가 안 열림
        }
    }

    static void hello(int n) throws Exception { for (int i = 0; i < n; i++) HTTP.send(HELLO, HttpResponse.BodyHandlers.ofString()); }
    static void stop(Process p) throws Exception { p.destroy(); if (!p.waitFor(60, TimeUnit.SECONDS)) p.destroyForcibly(); }
    static void exec(List<String> cmd) throws Exception { if (!start(cmd).waitFor(60, TimeUnit.SECONDS)) throw new IllegalStateException(cmd + " 시간 초과"); }

    static long rss(long pid) throws Exception {
        for (String l : Files.readAllLines(Path.of("/proc/" + pid + "/status"))) if (l.startsWith("VmRSS")) return Long.parseLong(l.replaceAll("\\D", "")) / 1024;
        return -1;
    }
    static long mb(String f) throws Exception { return Files.exists(Path.of(f)) ? Files.size(Path.of(f)) / 1024 / 1024 : 0; }
    static void clear(Path d) throws Exception { if (Files.exists(d)) try (var s = Files.walk(d)) { for (Path x : s.sorted(Comparator.reverseOrder()).toList()) Files.delete(x); } Files.createDirectories(d); }
}
