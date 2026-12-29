package ch36;

import static lab.Lab.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;

/** 앱은 2초만 기다려요. 서버는 안쪽 일(DB) 뒤에 바깥 회사에 묻고, 안 되면 한 번 더 물어요. */
public class Deadline {
    // #region deadline
    /** 끝나야 하는 시각 하나를 들고 다녀요. "몇 초"가 아니라 "언제까지"예요. */
    record Until(long at) {
        static Until in(long ms) {
            return new Until(System.nanoTime() + ms * 1_000_000);
        }
        long left() { return Math.max(0, (at - System.nanoTime()) / 1_000_000); }
    }
    static String withDeadline(long inside) throws Exception {
        var until = Until.in(2000 - 150);                 // 앞단에서 이미 150ms를 썼어요
        work(inside);
        for (int turn = 1; turn <= 2; turn++) {
            long mine = Math.min(500, until.left() - 200);        // 답을 만들 200ms는 남겨요
            if (mine < 100) break;                                // 어차피 못 끝내요. 시작하지 않아요
            if (ask(mine)) return "성공";
            if (turn == 1) work(Math.min(200, Math.max(0, until.left() - 700)));
        }
        return "날씨 없이 답함";
    }
    // #endregion
    // #region each
    static String eachOneSecond(long inside) throws Exception {
        work(inside);
        for (int turn = 1; turn <= 2; turn++) {
            if (ask(1000)) return "성공";                         // 저마다 1초
            if (turn == 1) work(200);
        }
        return "날씨 없이 답함";
    }
    // #endregion
    static void work(long ms) throws Exception { Thread.sleep(ms); }
    static final HttpClient http = HttpClient.newHttpClient(); static URI outside;
    static final Deque<Long> delays = new ConcurrentLinkedDeque<>();
    static boolean ask(long timeout) {
        try { return http.send(HttpRequest.newBuilder(outside).timeout(Duration.ofMillis(timeout)).build(), HttpResponse.BodyHandlers.discarding()).statusCode() == 204; } catch (Exception e) { return false; }
    }
    interface Way { String go(long inside) throws Exception; }
    static void run(String scene, long inside, List<Long> outsideMs) throws Exception {
        say("[%s]", scene);
        for (var w : List.<Map.Entry<String, Way>>of(Map.entry("저마다 1초", Deadline::eachOneSecond), Map.entry("끝날 시각 하나", Deadline::withDeadline))) {
            delays.clear(); delays.addAll(outsideMs); long t = System.nanoTime(); String said = w.getValue().go(inside); long ms = (System.nanoTime() - t) / 1_000_000 + 150;
            say("  %s%s%,5dms   앱은 %s", pad(w.getKey(), 16), pad(said, 16), ms / 10 * 10, ms <= 2000 ? "답을 받음" : "이미 떠남");
        }
    }
    public static void main(String[] a) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/", x -> { try (x) { Long d = delays.pollFirst(); Thread.sleep(d == null ? 5000 : d); x.sendResponseHeaders(204, -1); } catch (InterruptedException e) { throw new java.io.IOException(e); } });
        s.start(); outside = URI.create("http://127.0.0.1:" + s.getAddress().getPort() + "/"); delays.add(1L); ask(1000);
        run("모두 빠름: 안쪽 350ms, 바깥 100ms", 350, List.of(100L)); run("바깥이 첫 번째만 느림", 350, List.of(5000L, 100L));
        run("바깥이 계속 느림", 350, List.of(5000L, 5000L)); run("안쪽이 1,400ms 걸린 날, 바깥도 느림", 1400, List.of(5000L, 5000L));
        System.exit(0);
    }
}
