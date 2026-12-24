package moduta;

import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 학습용 가짜 바깥 시스템(잠금장치, 결제). 진짜 HTTP로 부르고, 응답이나 명령을 일부러 잃어버려요. */
class Outside implements AutoCloseable {
    enum Net { OK, LOSE_REPLY, LOSE_COMMAND, HOLD }
    final boolean remembers, answers; final List<String> effects = Collections.synchronizedList(new ArrayList<>());
    final Map<String, String> seen = new HashMap<>(); int newest; volatile Net net = Net.OK; final List<Runnable> held = new CopyOnWriteArrayList<>();
    final HttpServer server; final String url; final String done;

    /** remembers: 명령 번호를 기억하나, answers: 결과를 물으면 알려 주나 */
    Outside(String done, boolean remembers, boolean answers) throws Exception {
        this.done = done; this.remembers = remembers; this.answers = answers;
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.createContext("/", x -> {
            var p = x.getRequestURI().getPath().split("/"); String id = p[2]; Net now = net;
            switch (p[1]) {
                case "do" -> {
                    if (now == Net.LOSE_COMMAND) return;                                      // 닿지 않음. 연결만 매달려 있어요
                    if (now == Net.HOLD) { held.add(() -> run(id, Integer.parseInt(p[3]))); return; }   // 늦게 닿음
                    String said = run(id, Integer.parseInt(p[3])); if (now == Net.LOSE_REPLY) return; reply(x, said);
                }
                case "cancel" -> reply(x, cancel(id));
                default -> reply(x, answers ? find(id) : "CANNOT_TELL");
            }
        });
        server.start(); url = "http://127.0.0.1:" + server.getAddress().getPort();
    }
    // #region run
    /** 같은 명령 번호는 한 번만 하고, 두 번째부터는 앞의 답을 돌려줘요. */
    synchronized String run(String command, int generation) {
        String before = remembers ? seen.get(command) : null;
        if (before != null) return before;               // DONE 또는 CANCELLED
        if (generation < newest) return "TOO_OLD";       // 옛 대여의 명령
        newest = generation;
        effects.add(effect(command));                    // 진짜 효과
        seen.put(command, "DONE");
        return "DONE";
    }

    /** 아직 안 했으면 "이 번호는 앞으로도 하지 마"라고 적어요. */
    synchronized String cancel(String command) {
        String before = seen.putIfAbsent(command, "CANCELLED");
        return before == null ? "CANCELLED" : before;    // 이미 했으면 DONE
    }
    // #endregion
    private String effect(String command) { return command.startsWith("R-") ? "환불" : done; }
    synchronized String find(String command) { return seen.getOrDefault(command, "NOT_SEEN"); }
    void arrive() { held.forEach(Runnable::run); held.clear(); }                               // 늦은 명령이 이제 닿아요
    private static void reply(HttpExchange x, String said) throws java.io.IOException { byte[] b = said.getBytes(StandardCharsets.UTF_8); x.sendResponseHeaders(200, b.length); try (var o = x.getResponseBody()) { o.write(b); } }
    @Override public void close() { server.stop(0); }

    /** 부르는 쪽. 0.4초 안에 답이 없으면 포기해요. */
    static class Line {
        final String url; Line(String url) { this.url = url; }
        private static final HttpClient HTTP = HttpClient.newHttpClient();
        String send(String command, int generation) throws Exception { return get("/do/" + command + "/" + generation); }
        String find(String command) throws Exception { return get("/find/" + command); }
        String cancel(String command) throws Exception { return get("/cancel/" + command); }
        private String get(String path) throws Exception { return HTTP.send(HttpRequest.newBuilder(URI.create(url + path)).timeout(Duration.ofMillis(400)).build(), HttpResponse.BodyHandlers.ofString()).body(); }
    }
}
