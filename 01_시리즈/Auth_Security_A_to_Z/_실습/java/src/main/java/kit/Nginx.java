package kit;

import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;

/** 진짜 nginx를 Docker로 켜요. 설정의 PORT 자리에 빈 포트를 넣고, 이 컴퓨터(127.0.0.1)에서만 들어요. */
public final class Nginx implements AutoCloseable {
    public final int port; private final String box;
    public Nginx(String http) { this(http, null); }
    /** folder가 있으면 컨테이너 안에서 /lab으로 보여요(인증서와 키를 읽을 때). */
    public Nginx(String http, Path folder) {
        try {
            try (var s = new ServerSocket(0)) { port = s.getLocalPort(); }
            Path conf = Files.createTempFile("as-nginx", ".conf"); conf.toFile().deleteOnExit(); conf.toFile().setReadable(true, false);
            Files.writeString(conf, "events {}\nhttp {\n" + http.replace("PORT", "127.0.0.1:" + port) + "\n}\n");
            var cmd = new java.util.ArrayList<>(java.util.List.of("docker", "run", "-d", "--rm", "--network", "host", "--label", "as-lab=" + System.getenv().getOrDefault("BOX", "box"), "-v", conf + ":/etc/nginx/nginx.conf:ro"));
            if (folder != null) cmd.addAll(java.util.List.of("-v", folder + ":/lab:ro"));
            cmd.add("nginx:1.29"); box = run(cmd.toArray(String[]::new));
            for (int i = 0; ; i++) try (var s = new Socket()) { s.connect(new InetSocketAddress("127.0.0.1", port), 200); break; }
                catch (java.io.IOException e) { if (i > 50) throw new IllegalStateException("nginx가 안 켜졌어요: " + run("docker", "logs", box)); Kit.nap(100); }
        } catch (java.io.IOException e) { throw new IllegalStateException(e); }
    }
    /** nginx가 밖으로 적은 기록. */
    public String logs() { return run("docker", "logs", box); }
    public Web.Caller caller() { return new Web.Caller("http://127.0.0.1:" + port); }
    private static String run(String... cmd) {
        try { var p = new ProcessBuilder(cmd).redirectErrorStream(true).start(); String out = new String(p.getInputStream().readAllBytes()).strip(); if (p.waitFor() != 0) throw new IllegalStateException(out); return out; }
        catch (java.io.IOException | InterruptedException e) { throw new IllegalStateException(e); }
    }
    @Override public void close() { run("docker", "rm", "-f", box); }
}
