import com.sun.net.httpserver.*;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;

/**
 * 가상 잠금장치예요. 진짜 장비에는 연결하지 않아요. 장치는 별도의 HTTP 서버이고, 정한 순간에 명령이나 응답을 잃어버려요.
 * 승인 커밋, 명령 전달, 장치 실행, 확인 응답을 서로 다른 사건으로 기록해요.
 */
public class Lock {
    enum Fault { NONE, COMMAND_LOST, ACK_LOST, OFFLINE }

    // region device
    static class Device {
        final boolean remembers; String state = "잠김"; int motorRuns = 0; long lastSeq = 0; Fault fault = Fault.NONE;
        final Map<String, String> done = new HashMap<>();
        Device(boolean remembers) { this.remembers = remembers; }

        synchronized String run(String commandId, long seq, String want) {
            if (remembers && done.containsKey(commandId)) return done.get(commandId) + " (이미 한 명령)";
            if (remembers && seq < lastSeq) return state + " (늦게 온 옛 명령이라 무시)";
            state = want; motorRuns++; lastSeq = Math.max(lastSeq, seq);
            done.put(commandId, state);
            return state;
        }
    }
    // endregion

    static HttpServer serve(Device d) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/lock", ex -> {
            String[] q = Objects.requireNonNullElse(ex.getRequestURI().getQuery(), "").split("&");    // 명령: 번호&순서&상태
            Fault f = d.fault;
            if (q.length == 3) d.fault = f == Fault.OFFLINE ? f : Fault.NONE;                         // 고장은 한 번만
            if (f == Fault.OFFLINE || (q.length == 3 && f == Fault.COMMAND_LOST)) return;             // 아무 답도 안 해요
            String result = q.length == 3 ? d.run(q[0], Long.parseLong(q[1]), URLDecoder.decode(q[2], "UTF-8")) : d.state;
            if (q.length == 3 && f == Fault.ACK_LOST) return;                                         // 실행은 했는데 답이 사라져요
            byte[] b = result.getBytes("UTF-8");
            ex.sendResponseHeaders(200, b.length); ex.getResponseBody().write(b); ex.close();
        });
        s.start();
        return s;
    }

    static final HttpClient HTTP = HttpClient.newHttpClient();
    static String ask(HttpServer s, String query) throws Exception {                // 답이 없으면 null
        URI u = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/lock" + (query == null ? "" : "?" + query));
        try { return HTTP.send(HttpRequest.newBuilder(u).timeout(Duration.ofMillis(300)).build(), HttpResponse.BodyHandlers.ofString()).body(); }
        catch (HttpTimeoutException e) { return null; }
    }

    // region control
    /** 서버가 아는 상태: 승인 HELD와 따로, 명령마다 요청함 → 확인됨 또는 모름 */
    static String open(HttpServer s, String approvalId, boolean sameId) throws Exception {
        String known = "요청함";
        for (int attempt = 1; attempt <= 3; attempt++) {
            String id = sameId ? approvalId + "-open" : approvalId + "-open-" + attempt;
            String answer = ask(s, id + "&1&" + URLEncoder.encode("열림", "UTF-8"));
            System.out.println("    명령 " + attempt + " → " + (answer == null ? "300ms 동안 답 없음. 열렸는지 모름" : "확인: " + answer));
            if (answer != null) return "확인됨";
            known = "모름";
        }
        return known + ", 점검 목록으로";
    }
    // endregion

    public static void main(String[] args) throws Exception {
        for (Fault f : Fault.values()) for (boolean good : f == Fault.ACK_LOST ? new boolean[] {false, true} : new boolean[] {true}) {
            Device d = new Device(good); d.fault = f;
            HttpServer s = serve(d);
            System.out.println("[" + switch (f) { case NONE -> "정상"; case COMMAND_LOST -> "명령이 사라짐"; case ACK_LOST -> "실행 뒤 응답이 사라짐"; case OFFLINE -> "장치가 꺼짐"; }
                + (good ? "" : ", 명령마다 새 번호 + 기억 못 하는 장치") + "]");
            System.out.println("    승인 R1 커밋됨 (HELD)");
            String known = open(s, "R1", good);
            System.out.println("    서버가 아는 것: " + known + " / 장치의 진짜 상태: " + d.state + ", 모터 " + d.motorRuns + "번");
            s.stop(0);
        }
        Device d = new Device(true);
        System.out.println("[순서가 뒤집혀 도착] 반납한 뒤 옛 열기 명령이 늦게 옴");
        System.out.println("    2번 잠그기 → " + d.run("R1-close", 2, "잠김") + ",  1번 열기 → " + d.run("R1-open", 1, "열림") + ",  최종: " + d.state);
        System.exit(0);
    }
}
