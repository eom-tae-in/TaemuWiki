import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.spi.ToolProvider;
import java.util.stream.*;

/**
 * 18-01 JDK 도구 지도 — bin/ 폴더의 도구를 하나씩 띄워 보고(크기·ToolProvider·시작 시간), jps·jstat이 읽는 hsperfdata와
 * jcmd·jstack이 쓰는 attach의 차이, jwebserver, jnativescan, jhsdb를 실제로 확인해요.
 *   javac -d out Tools.java && java -Dstdout.encoding=UTF-8 -cp out Tools
 */
public class Tools {
    static final Path BIN = Path.of(System.getProperty("java.home"), "bin");
    record Run(int exit, List<String> out, double ms) {}
    static Run run(long timeoutSec, String... cmd) throws Exception {
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        p.getOutputStream().close();
        boolean done = p.waitFor(timeoutSec, TimeUnit.SECONDS);
        if (!done) p.destroyForcibly();
        List<String> out = new String(p.getInputStream().readAllBytes(), "UTF-8").lines().filter(l -> !l.startsWith("Picked up")).toList();
        return new Run(done ? p.exitValue() : -1, out, (System.nanoTime() - t) / 1e6);
    }
    static String tool(String n) { return BIN.resolve(n).toString(); }

    public static void main(String[] a) throws Exception {
        if (a.length > 0 && a[0].equals("sleep")) { Thread.sleep(Long.parseLong(a[1])); return; }
        inventory();
        perfdataVsAttach();
        attachTiming();
        webserver();
        nativescan();
        hsdb();
    }

    // =============== ① 목록 ===============
    static final Map<String, String> PROBE = new LinkedHashMap<>();
    static {
        String[][] p = { { "java", "-version" }, { "javac", "-version" }, { "jar", "--version" }, { "javadoc", "--version" }, { "javap", "-version" }, { "jdeps", "--version" },
                { "jdeprscan", "--version" }, { "jnativescan", "--version" }, { "jlink", "--version" }, { "jmod", "--version" }, { "jimage", "--version" }, { "jpackage", "--version" },
                { "jshell", "--version" }, { "jdb", "-version" }, { "jcmd", "-h" }, { "jps", "-help" }, { "jstat", "-help" }, { "jinfo", "-h" }, { "jmap", "-h" }, { "jstack", "-h" },
                { "jfr", "--version" }, { "jhsdb", "--help" }, { "jstatd", "-help" }, { "jwebserver", "-version" }, { "keytool", "-help" }, { "jarsigner", "-help" },
                { "serialver", "-help" }, { "jrunscript", "-help" }, { "jconsole", "(GUI — 실행 안 함)" }, { "rmiregistry", "(서버 — 실행 안 함)" } };
        for (String[] x : p) PROBE.put(x[0], x[1]);
    }
    static void inventory() throws Exception {
        List<String> names;
        try (var s = Files.list(BIN)) { names = s.map(x -> x.getFileName().toString()).sorted().toList(); }
        System.out.printf("① %s 의 도구 %d개 — 실행 파일 크기, 같은 JVM 안에서 부를 수 있는지(ToolProvider), 한 번 띄우는 데 걸린 시간%n", BIN, names.size());
        Set<String> providers = ServiceLoader.load(ToolProvider.class, ClassLoader.getSystemClassLoader()).stream().map(pv -> pv.get().name()).collect(Collectors.toCollection(TreeSet::new));
        for (String n : names) {
            String flag = PROBE.getOrDefault(n, "--help");
            String timing = "";
            if (!flag.startsWith("(")) {
                Run r = run(10, tool(n), flag);
                String first = r.out().stream().filter(l -> !l.isBlank()).findFirst().orElse("").trim();
                if (first.length() > 60) first = first.substring(0, 60) + "…";
                timing = String.format("%5.0f ms · %s", r.ms(), first);
            } else timing = "        " + flag;
            System.out.printf("   %-12s %,6d B  %-12s %s%n", n, Files.size(BIN.resolve(n)), providers.contains(n) ? "ToolProvider" : "", timing);
        }
        System.out.println("   ToolProvider로 등록된 도구: " + providers);
    }

    // =============== ② hsperfdata vs attach ===============
    static void perfdataVsAttach() throws Exception {
        System.out.println("\n② jps·jstat은 hsperfdata 파일을, jcmd·jstack은 attach를 써요 — 옵션별로 누가 보이나");
        Path perfDir = Path.of(System.getProperty("java.io.tmpdir"), "hsperfdata_" + System.getProperty("user.name"));
        String[][] cfgs = { {}, { "-XX:-UsePerfData" }, { "-XX:+DisableAttachMechanism" } };
        String[] names = { "기본", "-XX:-UsePerfData", "-XX:+DisableAttachMechanism" };
        for (int k = 0; k < cfgs.length; k++) {
            List<String> cmd = new ArrayList<>(List.of(tool("java")));
            cmd.addAll(List.of(cfgs[k]));
            cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "Tools", "sleep", "20000"));
            Process child = new ProcessBuilder(cmd).start();
            Thread.sleep(1500);
            String pid = String.valueOf(child.pid());
            Path perf = perfDir.resolve(pid);
            String perfInfo = Files.exists(perf) ? String.format("있음(%,d B)", Files.size(perf)) : "없음";
            boolean inJps = run(10, tool("jps")).out().stream().anyMatch(l -> l.startsWith(pid + " "));
            Run jstat = run(10, tool("jstat"), "-gcutil", pid);
            Run jcmd = run(10, tool("jcmd"), pid, "VM.uptime");
            System.out.printf("   %-30s hsperfdata/%s %-12s · jps에 보임 %-5s · jstat %-28s · jcmd %s%n", names[k], pid, perfInfo, inJps,
                    jstat.exit() == 0 ? "됨(" + jstat.out().get(1).trim().replaceAll("\\s+", " ").substring(0, 20) + "…)" : "안 됨: " + shortErr(jstat),
                    jcmd.exit() == 0 ? "됨(" + jcmd.out().get(jcmd.out().size() - 1).trim() + ")" : "안 됨: " + shortErr(jcmd));
            child.destroy();
            child.waitFor();
        }
    }
    static String shortErr(Run r) {
        String s = r.out().stream().filter(l -> !l.isBlank() && !l.matches("\\d+:")).findFirst().orElse("(출력 없음)").trim();
        return s.length() > 70 ? s.substring(0, 70) + "…" : s;
    }

    // =============== ③ attach의 첫 연결 ===============
    static void attachTiming() throws Exception {
        System.out.println("\n③ attach — 첫 연결 때 대상 JVM이 듣기 시작해요(/tmp/.java_pid<pid> 소켓)");
        for (String[] f : new String[][] { {}, { "-XX:+StartAttachListener" } }) {
            List<String> cmd = new ArrayList<>(List.of(tool("java")));
            cmd.addAll(List.of(f));
            cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "Tools", "sleep", "20000"));
            Process child = new ProcessBuilder(cmd).start();
            Thread.sleep(1500);
            String pid = String.valueOf(child.pid());
            Path sock = Path.of(System.getProperty("java.io.tmpdir"), ".java_pid" + pid);
            boolean before = Files.exists(sock);
            Run r1 = run(10, tool("jcmd"), pid, "VM.uptime");
            boolean after = Files.exists(sock);
            Run r2 = run(10, tool("jcmd"), pid, "VM.uptime");
            System.out.printf("   %-26s 소켓: 연결 전 %-5s → 후 %-5s · jcmd 첫 번째 %.0f ms · 두 번째 %.0f ms%n", f.length == 0 ? "기본" : f[0], before, after, r1.ms(), r2.ms());
            child.destroy();
            child.waitFor();
        }
    }

    // =============== ④ jwebserver ===============
    static void webserver() throws Exception {
        System.out.println("\n④ jwebserver — 폴더 하나를 정적 파일로 내주는 간단한 웹 서버(JDK 18, JEP 408)");
        Path dir = Files.createTempDirectory("www");
        Files.writeString(dir.resolve("hello.txt"), "안녕, jwebserver\n");
        Process srv = new ProcessBuilder(tool("jwebserver"), "-p", "18081", "-d", dir.toString(), "-o", "info").redirectErrorStream(true).start();
        BufferedReader rd = new BufferedReader(new InputStreamReader(srv.getInputStream(), "UTF-8"));
        List<String> log = new ArrayList<>();
        String line;
        while ((line = rd.readLine()) != null) { if (!line.startsWith("Picked up")) log.add(line); if (line.startsWith("URL")) break; }
        HttpResponse<String> resp = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/hello.txt")).build(), HttpResponse.BodyHandlers.ofString());
        HttpResponse<String> post = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:18081/hello.txt")).POST(HttpRequest.BodyPublishers.ofString("x")).build(), HttpResponse.BodyHandlers.ofString());
        Thread.sleep(300);
        while (rd.ready() && (line = rd.readLine()) != null) log.add(line);
        log.forEach(l -> System.out.println("   서버: " + l));
        System.out.printf("   GET /hello.txt → %d · %s · Content-Type %s%n", resp.statusCode(), resp.body().trim(), resp.headers().firstValue("content-type").orElse("?"));
        System.out.printf("   POST /hello.txt → %d (GET·HEAD만 받아요)%n", post.statusCode());
        srv.destroy();
        srv.waitFor();
        Files.delete(dir.resolve("hello.txt"));
        Files.delete(dir);
    }

    // =============== ⑤ jnativescan · jdeps ===============
    static void nativescan() throws Exception {
        System.out.println("\n⑤ jnativescan(JDK 24) — jar 안에서 네이티브 메서드·제한된 메서드(FFM) 호출 찾기, jdeps로 모듈 의존성");
        Path d = Files.createTempDirectory("ns");
        Path src = d.resolve("Nat.java");
        Files.writeString(src, """
                import java.lang.foreign.*;
                public class Nat {
                    static native int legacy(int x);                         // JNI 네이티브 메서드
                    public static void main(String[] a) throws Throwable {
                        Linker l = Linker.nativeLinker();
                        var strlen = l.downcallHandle(l.defaultLookup().find("strlen").orElseThrow(),
                                FunctionDescriptor.of(ValueLayout.JAVA_LONG, ValueLayout.ADDRESS));   // 제한된 메서드(restricted)
                        System.out.println(strlen);
                    }
                }
                """);
        int rc = javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "-d", d.resolve("c").toString(), src.toString());
        ToolProvider.findFirst("jar").orElseThrow().run(System.out, System.err, "cf", d.resolve("nat.jar").toString(), "-C", d.resolve("c").toString(), ".");
        Run ns = run(30, tool("jnativescan"), "--class-path", d.resolve("nat.jar").toString());
        ns.out().forEach(l -> System.out.println("   jnativescan: " + l));
        Run dep = run(30, tool("jdeps"), "--print-module-deps", d.resolve("nat.jar").toString());
        System.out.println("   jdeps --print-module-deps: " + String.join(" ", dep.out()) + (rc == 0 ? "" : " (컴파일 실패)"));
        try (var s = Files.walk(d)) { s.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); }
    }

    // =============== ⑥ jhsdb ===============
    static void hsdb() throws Exception {
        System.out.println("\n⑥ jhsdb(서비스 가능성 에이전트) — attach가 아니라 운영체제 디버거 기능(ptrace)으로 JVM 메모리를 직접 읽음");
        Process child = new ProcessBuilder(tool("java"), "-cp", System.getProperty("java.class.path"), "Tools", "sleep", "20000").start();
        Thread.sleep(1500);
        Run r = run(60, tool("jhsdb"), "jstack", "--pid", String.valueOf(child.pid()));
        System.out.printf("   jhsdb jstack --pid: 종료 코드 %d · %.0f ms%n", r.exit(), r.ms());
        r.out().stream().filter(l -> !l.isBlank()).limit(6).forEach(l -> System.out.println("     " + (l.length() > 110 ? l.substring(0, 110) + "…" : l)));
        child.destroy();
        child.waitFor();
    }
}
