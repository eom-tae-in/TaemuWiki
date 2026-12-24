package moduta;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import tools.jackson.databind.ObjectMapper;

/** 진짜 서버 프로세스 하나. moduta.jar를 따로 띄우고, 멈추거나(SIGSTOP) 깨우거나(SIGCONT) 죽여요(SIGKILL). */
class Pod implements AutoCloseable {
    final Process process; final String url; final HttpClient http = HttpClient.newHttpClient(); private final ObjectMapper json = new ObjectMapper();

    Pod(String db, String... options) throws Exception {
        int port; try (var free = new ServerSocket(0)) { port = free.getLocalPort(); }
        url = "http://127.0.0.1:" + port;
        var command = new java.util.ArrayList<>(java.util.List.of(System.getProperty("java.home") + "/bin/java", "-Xmx256m", "-jar", Path.of(System.getProperty("moduta.jar")).toString(),
                "--spring.profiles.active=" + db, "--server.port=" + port, "--logging.level.root=off"));
        command.addAll(java.util.List.of(options));
        process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        for (int i = 0; i < 300; i++) {
            try (var s = new Socket()) { s.connect(new InetSocketAddress("127.0.0.1", port), 100); return; } catch (IOException e) { Thread.sleep(100); }
        }
        throw new IllegalStateException("서버가 뜨지 않았어요");
    }
    void freeze() throws Exception { signal("-STOP"); }
    void thaw() throws Exception { signal("-CONT"); }
    void kill() throws Exception { process.destroyForcibly().waitFor(10, TimeUnit.SECONDS); }
    private void signal(String s) throws Exception { new ProcessBuilder("kill", s, "" + process.pid()).start().waitFor(); }

    Service.Answer post(String rider, String key, String bike, Duration limit) {
        return send(HttpRequest.newBuilder(URI.create(url + "/tenants/A/approvals")).timeout(limit).header("Content-Type", "application/json")
                .header("X-Rider", rider).header("Idempotency-Key", key).POST(HttpRequest.BodyPublishers.ofString("{\"bikeId\":\"" + bike + "\"}")).build());
    }
    Service.Answer post(String rider, String key, String bike) { return post(rider, key, bike, Duration.ofSeconds(15)); }
    String find(String rider, String key) { return send(HttpRequest.newBuilder(URI.create(url + "/tenants/A/commands/" + key)).header("X-Rider", rider).build()).body().path("status").asString(); }
    private Service.Answer send(HttpRequest r) {
        try { var a = http.send(r, HttpResponse.BodyHandlers.ofString()); return new Service.Answer(a.statusCode(), json.readTree(a.body().isEmpty() ? "{}" : a.body())); }
        catch (IOException e) { return Service.Answer.NONE; }                        // 시간 초과, 연결 거부, 끊김: 손님에게는 모두 "응답 없음"
        catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    @Override public void close() throws Exception { thaw(); kill(); http.close(); }
}
