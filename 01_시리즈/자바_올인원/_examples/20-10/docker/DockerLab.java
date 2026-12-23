import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.stream.*;

// 7절의 Dockerfile을 진짜로 빌드하고 돌려 본다 (Docker 필요). 추가 빌드 옵션: -DbuildArgs="--network=host …"
public class DockerLab {
    record Out(int code, String text, long ms) { }
    static Out sh(String... cmd) throws Exception {
        long t = System.nanoTime();
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String s = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
        return new Out(p.waitFor(), s, (System.nanoTime() - t) / 1_000_000);
    }
    static Out build(String tag, Path dir) throws Exception {
        List<String> c = new ArrayList<>(List.of("docker", "build", "--progress=plain", "-t", tag));
        String extra = System.getProperty("buildArgs", ""); if (!extra.isBlank()) c.addAll(List.of(extra.split(" ")));
        c.add(dir.toString());
        Out o = sh(c.toArray(String[]::new));
        if (o.code() != 0) throw new IllegalStateException(o.text());
        return o;
    }
    static List<String> layers(String tag) throws Exception { return List.of(sh("docker", "image", "inspect", tag, "--format", "{{range .RootFS.Layers}}{{println .}}{{end}}").text().split("\n")); }
    static List<String[]> history(String tag) throws Exception {          // 크기가 0이 아닌 층만, 아래에서 위로
        return sh("docker", "history", "--no-trunc", "--human=false", "--format", "{{.Size}}\t{{.CreatedBy}}", tag).text().lines().map(l -> l.split("\t", 2)).filter(a -> !a[0].equals("0")).toList().reversed();
    }
    static Path copy(Path to, String version) throws IOException {
        Path from = Path.of("");
        for (String f : List.of("pom.xml", "Dockerfile", ".dockerignore", "src/main/java/com/acme/Main.java")) {
            Files.createDirectories(to.resolve(f).getParent());
            Files.writeString(to.resolve(f), Files.readString(from.resolve(f)).replace("VERSION = \"v1\"", "VERSION = \"" + version + "\", BUILD = \"" + System.nanoTime() + "\""));   // 매번 새 코드
        }
        return to;
    }
    static int startMs(String... run) throws Exception {
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < 5; i++) { Matcher m = Pattern.compile("약 (\\d+) ms").matcher(sh(run).text()); if (m.find()) l.add(Integer.parseInt(m.group(1))); }
        Collections.sort(l); return l.get(l.size() / 2);
    }
    static void stop(String title, String... run) throws Exception {
        String id = sh(run).text().lines().reduce((a, b) -> b).orElseThrow();
        for (int i = 0; i < 50 && !sh("docker", "logs", id).text().contains("시작에"); i++) Thread.sleep(100);
        String pid1 = sh("docker", "exec", id, "sh", "-c", "tr '\\0' ' ' < /proc/1/cmdline").text();
        Out o = sh("docker", "stop", id);
        String log = sh("docker", "logs", id).text(), code = sh("docker", "inspect", id, "--format", "{{.State.ExitCode}}").text();
        System.out.printf("   %-34s PID 1 = %-12s docker stop %,6d ms  종료 코드 %s  훅 %s%n", title, pid1.substring(0, Math.min(12, pid1.length())).strip(), o.ms(), code, log.contains("훅:") ? "실행됨" : "안 돌음");
        sh("docker", "rm", "-f", id);
    }

    public static void main(String[] args) throws Exception {
        Path tmp = Files.createTempDirectory("docker-lab");
        Path v1 = copy(tmp.resolve("v1"), "v1"), v2 = copy(tmp.resolve("v2"), "v2");
        System.out.println("⑤ 빌드");
        build("shop:v1", v1);
        Out again = build("shop:v2", v2);
        System.out.println("   앱 코드 한 줄만 바꾼 v2 빌드에서 캐시로 넘어간 단계:");
        Matcher m = Pattern.compile("(?m)^#(\\d+) (\\[[^\\n]*)$").matcher(again.text()); Map<String, String> step = new LinkedHashMap<>();
        while (m.find()) step.putIfAbsent(m.group(1), m.group(2));
        step.forEach((k, v) -> { if (!v.contains("FROM") && !v.contains("internal") && !v.startsWith("[context")) System.out.printf("   %-6s %s%n", again.text().contains("#" + k + " CACHED") ? "캐시" : "다시", v.length() > 95 ? v.substring(0, 95) + "…" : v); });

        System.out.println("\n⑥ v1 → v2에서 바뀐 층");
        List<String> a = layers("shop:v1"), b = layers("shop:v2"); List<String[]> h = history("shop:v2");
        for (int i = 0; i < b.size(); i++)
            System.out.printf("   %s  %,12d B  %s%n", a.get(i).equals(b.get(i)) ? "같음" : "다름", Long.parseLong(h.get(i)[0]), h.get(i)[1].replaceAll("^RUN /bin/sh -c ", "RUN ").replaceAll(" # buildkit$", "").replaceAll("^(.{70}).+", "$1…"));

        System.out.println("\n⑦ 실행");
        sh("docker", "run", "--rm", "shop:v2", "--train").text().lines().forEach(l -> System.out.println("   " + l));
        System.out.println("   LANG을 비우면: " + sh("docker", "run", "--rm", "-e", "LANG=", "shop:v2", "--train").text().lines().reduce((x, y) -> y).orElse(""));
        System.out.println("   시작 시간 가운데값(5번): AOT 캐시 있음 " + startMs("docker", "run", "--rm", "shop:v2", "--train") + " ms, 없음 "
                + startMs("docker", "run", "--rm", "--entrypoint", "/opt/java/bin/java", "shop:v2", "-cp", "app.jar:lib/*", "com.acme.Main", "--train") + " ms");
        System.out.println("   -m 256m로 제한하면: " + sh("docker", "run", "--rm", "-m", "256m", "shop:v2", "--train").text().lines().filter(l -> l.contains("힙")).map(l -> l.replaceAll(".*(힙 최대 \\d+ MB).*", "$1")).findFirst().orElse(""));

        System.out.println("\n⑧ docker stop (유예 시간 기본 10초)");
        stop("exec 형식", "docker", "run", "-d", "shop:v2");
        stop("셸이 PID 1", "docker", "run", "-d", "--entrypoint", "/bin/sh", "shop:v2", "-c", "/opt/java/bin/java -cp 'app.jar:lib/*' com.acme.Main; echo done");
        stop("셸 + exec", "docker", "run", "-d", "--entrypoint", "/bin/sh", "shop:v2", "-c", "exec /opt/java/bin/java -cp 'app.jar:lib/*' com.acme.Main");
        stop("exec 형식 + docker run --init", "docker", "run", "-d", "--init", "shop:v2");
    }
}
