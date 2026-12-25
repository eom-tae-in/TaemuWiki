package ch42;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.util.*;
import remote.RentalSide;

/** 반납 한 번에 여섯 번 묻는 코드와 한 번에 묻는 코드. 망의 왕복 시간을 바꿔 가며 재요. */
public class Chatty {
    static volatile int trip; static int port;
    static void call(String what) throws Exception {
        if (trip < 0) { answer(what); return; }                       // 메서드 호출
        var q = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).POST(HttpRequest.BodyPublishers.ofString(what)).build();
        RentalSide.HTTP.send(q, HttpResponse.BodyHandlers.ofString());
    }
    static String answer(String what) { return what.length() + ""; }
    //#region two
    static void sixTimes() throws Exception {
        for (String q : List.of("정책?", "대상?", "지난 지급?", "계산",
                "저장", "잔액?")) call(q);
    }
    static void once() throws Exception { call("반납했어요: R1, U1, 14:59:59.999"); }
    //#endregion
    interface Work { void run() throws Exception; }
    static String ms(Work w) throws Exception { var all = new ArrayList<Double>(); for (int i = 0; i < 40; i++) { long t = System.nanoTime(); w.run(); if (i >= 19) all.add((System.nanoTime() - t) / 1e6); } Collections.sort(all); double m = all.get(10); return m < 0.05 ? "0.1ms 안" : "%.0fms".formatted(m); }

    public static void main(String[] args) throws Exception {
        System.setProperty("sun.net.httpserver.nodelay", "true"); var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        s.createContext("/", x -> { nap(trip); byte[] b = answer(new String(x.getRequestBody().readAllBytes(), "UTF-8")).getBytes(); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close(); }); s.start(); port = s.getAddress().getPort();
        int[] w = {30, 14, 12}; row(w, "부르는 길", "여섯 번 묻기", "한 번 묻기");
        for (int t : new int[]{-1, 1, 5, 20}) { trip = t; row(w, t < 0 ? "메서드 호출" : "HTTP, 왕복 " + t + "ms", ms(Chatty::sixTimes), ms(Chatty::once)); }
        s.stop(0); say(""); say("한 번에 99.9%%가 되는 호출을 여섯 번 이으면 모두 될 확률은 %.1f%%", Math.pow(0.999, 6) * 100);
    }
}
