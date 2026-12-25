package ch43;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import remote.RentalSide;

/** 내 정보 화면이 네 서비스에 물어요. 차례로, 함께, 그리고 하나가 멈췄을 때. */
public class OneScreen {
    static final Map<String, Integer> SPEED = new LinkedHashMap<>(); static { SPEED.put("대여", 60); SPEED.put("보상", 80); SPEED.put("대여소", 40); SPEED.put("알림", 100); }
    static final Map<String, Integer> port = new HashMap<>(); static volatile String dead = "";
    static HttpServer start(String name) throws Exception { var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newCachedThreadPool()); s.createContext("/", x -> { nap(name.equals(dead) ? 5000 : SPEED.get(name)); byte[] b = name.getBytes("UTF-8"); try { x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); } catch (java.io.IOException gone) { } x.close(); }); s.start(); port.put(name, s.getAddress().getPort()); return s; }

    //#region ask
    static CompletableFuture<String> ask(String name, int limitMs) {
        var q = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + port.get(name) + "/"))
                .timeout(Duration.ofMillis(limitMs)).build();
        return RentalSide.HTTP.sendAsync(q, HttpResponse.BodyHandlers.ofString())
                .thenApply(HttpResponse::body);
    }
    static List<String> inTurn() {
        return SPEED.keySet().stream()
                .map(n -> ask(n, 1000).join()).toList();
    }
    //#endregion
    //#region together
    static List<String> together() {
        var all = SPEED.keySet().stream().map(n -> ask(n, 1000)).toList();
        return all.stream().map(CompletableFuture::join).toList();
    }
    /** 없어도 되는 칸은 비우고, 비웠다고 말해요. 대여는 꼭 있어야 해요. */
    static List<String> withHoles() {
        var all = SPEED.keySet().stream().map(n -> n.equals("대여")
                ? ask(n, 1000)
                : ask(n, 300).exceptionally(e -> n + "(잠시 못 불러옴)")).toList();
        return all.stream().map(CompletableFuture::join).toList();
    }
    //#endregion
    interface Screen { List<String> show(); }
    static String[] time(Screen s) { long t = System.nanoTime(); String got; try { got = String.join(", ", s.show()); } catch (CompletionException e) { got = "화면 전체 실패"; } return new String[]{"%.1f초".formatted((System.nanoTime() - t) / 1e9), got}; }

    public static void main(String[] args) throws Exception {
        for (String n : SPEED.keySet()) start(n); together();
        int[] w = {20, 11, 13}; row(w, "묻는 방법", "모두 정상", "보상이 멈춤", "보상이 멈췄을 때의 화면");
        var ways = new LinkedHashMap<String, Screen>(); ways.put("차례로", OneScreen::inTurn); ways.put("함께", OneScreen::together); ways.put("함께, 빈칸 허용", OneScreen::withHoles);
        ways.forEach((name, s) -> { dead = ""; var a = time(s); dead = "보상"; var b = time(s); row(w, name, a[0], b[0], b[1]); });
        System.exit(0);
    }
}
