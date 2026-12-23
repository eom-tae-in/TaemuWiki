import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 27-15 ⑧ 진짜 Spring Boot 앱으로 본 28의 AOT 코드(JEP 544). 26-04의 앱을 그대로 써요.
 * 준비: cd ../../26-04/real && mvn -q package && java -Djarmode=tools -jar build/app.jar extract --destination build/extracted
 * 실행: java BootAot.java ../../26-04/real/build/extracted/app.jar      (JDK 28 조기 접근 빌드)
 */
public class BootAot {
    static final String JAVA = System.getProperty("java.home") + "/bin/java";
    static final int RUNS = 5, PORT = 18080, WARM = 3000;
    static final HttpClient HTTP = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    static final HttpRequest HELLO = HttpRequest.newBuilder(URI.create("http://localhost:" + PORT + "/hello")).build();

    public static void main(String[] a) throws Exception {
        String cache = Path.of(System.getProperty("java.io.tmpdir"), "boot.aot").toString();
        Process t = start(List.of("-XX:AOTCacheOutput=" + cache), a[0]);      // 훈련: 요청 3000개까지
        first(t); hello(WARM); t.destroy(); t.waitFor();
        System.out.println("AOT 캐시 " + Path.of(cache).toFile().length() / 1024 / 1024 + "MB (훈련: 요청 " + WARM + "개)");
        show("캐시 없음               ", List.of(), a[0]);
        show("AOT 캐시, 기계어는 끔   ", List.of("-XX:AOTCache=" + cache, "-XX:+UnlockDiagnosticVMOptions", "-XX:-AOTCodeCaching"), a[0]);
        show("AOT 캐시 + 기계어(544)  ", List.of("-XX:AOTCache=" + cache), a[0]);
        System.exit(0);
    }

    static void show(String name, List<String> opt, String jar) throws Exception {
        List<Long> f = new ArrayList<>(), n = new ArrayList<>(), c = new ArrayList<>();
        for (int i = 0; i < RUNS; i++) {
            Process p = start(opt, jar);
            f.add(first(p));
            long t0 = System.nanoTime(); hello(300); n.add((System.nanoTime() - t0) / 1_000_000);
            c.add(p.toHandle().info().totalCpuDuration().orElseThrow().toMillis());
            p.destroy(); p.waitFor();
        }
        System.out.println("  " + name + " 첫 응답 " + range(f) + " | 다음 300개 " + range(n) + " | 그때까지 쓴 CPU 시간 " + range(c));
    }

    static String range(List<Long> l) { l.sort(null); return "%,d~%,dms(가운데 %,d)".formatted(l.getFirst(), l.getLast(), l.get(l.size() / 2)); }
    static long t0;
    static Process start(List<String> opt, String jar) throws Exception {
        List<String> cmd = new ArrayList<>(List.of(JAVA, "-Dserver.port=" + PORT)); cmd.addAll(opt); cmd.addAll(List.of("-jar", jar));
        t0 = System.nanoTime();
        return new ProcessBuilder(cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }
    static long first(Process p) throws Exception {
        while (true) {
            if (!p.isAlive()) throw new IllegalStateException("앱이 끝나 버렸어요");
            try { if (HTTP.send(HELLO, HttpResponse.BodyHandlers.ofString()).statusCode() == 200) return (System.nanoTime() - t0) / 1_000_000; }
            catch (java.io.IOException e) { Thread.sleep(2); }
        }
    }
    static void hello(int n) throws Exception { for (int i = 0; i < n; i++) HTTP.send(HELLO, HttpResponse.BodyHandlers.ofString()); }
}
