package ch32;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 자물쇠 1,000개에 "열어 줘"를 한 번씩 보내요. 어디서 끊길지는 미리 정해 뒀어요(가정). 서버의 규칙 넷이 현장과 얼마나 다르게 적는지 세요. */
public class Device {
    // #region cuts
    enum Cut { NONE, RADIO, MOTOR, REPORT, GATEWAY }
    static Cut cut(int i) {
        if (i < 20) return Cut.RADIO;      // 통신사는 200, 자물쇠에는 안 닿음
        if (i < 35) return Cut.MOTOR;      // 닿았지만 모터가 걸림. "걸렸어요"는 도착
        if (i < 50) return Cut.REPORT;     // 열렸는데 "열렸어요"가 사라짐
        if (i < 60) return Cut.GATEWAY;    // 열렸는데 통신사의 답도 확인도 사라짐
        return Cut.NONE;
    }
    // #endregion
    static final HttpClient http = HttpClient.newHttpClient();
    static final Map<Integer, String> did = new ConcurrentHashMap<>();       // 자물쇠가 한 일. 명령마다
    static final Map<Integer, CompletableFuture<String>> reports = new ConcurrentHashMap<>();
    static String site;

    static HttpServer gateway() throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/open/", x -> { try (x) {
            int i = Integer.parseInt(x.getRequestURI().getPath().substring(6)); var cut = cut(i);
            if (cut != Cut.RADIO) did.put(i, cut == Cut.MOTOR ? "JAMMED" : "OPENED");
            if (cut == Cut.NONE || cut == Cut.MOTOR) reports.get(i).complete(did.get(i));
            if (cut == Cut.GATEWAY) Thread.sleep(600);
            x.sendResponseHeaders(200, -1);
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); } });
        s.setExecutor(Executors.newVirtualThreadPerTaskExecutor()); s.start(); return s;
    }
    static boolean send(int ride) {
        try {
            var q = HttpRequest.newBuilder(URI.create(site + "/open/" + ride)).timeout(Duration.ofMillis(300)).build();
            return http.send(q, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (Exception e) { return false; }
    }
    static String report(int ride) {                                         // 기다려도 안 오면 null
        try { return reports.get(ride).get(300, TimeUnit.MILLISECONDS); } catch (Exception e) { return null; }
    }
    /** "그 명령을 했나요?" 자물쇠에 닿지 않으면 null */
    static String askCommand(int ride) { return cut(ride) == Cut.RADIO ? null : did.get(ride); }
    /** "지금 열려 있나요?" 확인이 사라진 열다섯 가운데 다섯은 그 사이 이용자가 잠깐 세우고 잠갔어요 */
    static String askNow(int ride) { String r = askCommand(ride); return ride >= 35 && ride < 40 ? "CLOSED" : r; }

    // #region rules
    static String httpIsSuccess(int ride) {               // 200이면 열렸겠지
        return send(ride) ? "ACTIVE" : "CANCELLED";
    }
    static String silenceIsFailure(int ride) {            // 확인이 없으면 안 열렸겠지
        send(ride);
        return "OPENED".equals(report(ride)) ? "ACTIVE" : "CANCELLED";
    }
    static String askThenAdmit(int ride) {                // 묻고, 그래도 모르면 모른다고
        send(ride);
        String said = report(ride);
        if (said == null) said = askCommand(ride);        // "C를 했나요?"
        if (said == null) return "REVIEW";
        return said.equals("OPENED") ? "ACTIVE" : "CANCELLED";
    }
    // #endregion
    static String askNowThenAdmit(int ride) {
        send(ride); String said = report(ride); if (said == null) said = askNow(ride);
        return said == null ? "REVIEW" : said.equals("OPENED") ? "ACTIVE" : "CANCELLED";
    }
    interface Rule { String decide(int ride); }
    static void run(String name, Rule rule) throws Exception {
        did.clear(); reports.clear(); for (int i = 0; i < 1000; i++) reports.put(i, new CompletableFuture<>());
        var wrote = new ConcurrentHashMap<Integer, String>();
        try (var many = Executors.newFixedThreadPool(50)) { for (int i = 0; i < 1000; i++) { int ride = i; many.submit(() -> wrote.put(ride, rule.decide(ride))); } }
        int ghost = 0, lost = 0, unsure = 0;
        for (int i = 0; i < 1000; i++) { boolean opened = "OPENED".equals(did.get(i)); String w = wrote.get(i);
            if (w.equals("REVIEW")) unsure++; else if (w.equals("ACTIVE") && !opened) ghost++; else if (w.equals("CANCELLED") && opened) lost++; }
        say("%s%3d건 %17d건 %14d건", pad(name, 28), ghost, lost, unsure);
    }
    public static void main(String[] a) throws Exception {
        var s = gateway(); site = "http://127.0.0.1:" + s.getAddress().getPort();
        say("서버의 규칙            '이용 중'인데 닫힘  '취소'인데 열렸음  모른다고 적음");
        run("200이면 성공", Device::httpIsSuccess); run("확인이 없으면 취소", Device::silenceIsFailure);
        run("없으면 '지금 열렸나요?'", Device::askNowThenAdmit); run("없으면 '그 명령 했나요?'", Device::askThenAdmit);
        s.stop(0); System.exit(0);
    }
}
