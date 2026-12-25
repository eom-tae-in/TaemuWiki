package ch45;

import static kit.Kit.*;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.Arrays;

/** 모의 자물쇠. 실제 장치가 아니에요. how: ok, refuse(배터리 없음), lost(열고 답이 사라짐), slow(1.2초 뒤에 엶) */
public class LockServer {
    static final ConcurrentHashMap<String, String> opened = new ConcurrentHashMap<>();
    static java.util.Map<String, String> query(HttpExchange x) { return Arrays.stream(x.getRequestURI().getQuery().split("&")).map(p -> p.split("=")).collect(Collectors.toMap(p -> p[0], p -> p[1])); }
    static void answer(HttpExchange x, int code, String body) throws java.io.IOException { byte[] b = body.getBytes("UTF-8"); x.sendResponseHeaders(code, b.length); x.getResponseBody().write(b); x.close(); }

    static void open(HttpExchange x) throws java.io.IOException {
        var q = query(x); String how = q.get("how");
        if (how.equals("slow")) nap(1200);
        //#region until
        // 부탁에 적힌 시각이 지났으면 열지 않아요
        long until = Long.parseLong(q.getOrDefault("until", "9999999999999"));
        if (System.currentTimeMillis() > until) { answer(x, 410, "TOO_LATE"); return; }
        //#endregion
        if (how.equals("refuse")) { answer(x, 409, "NO_BATTERY"); return; }
        opened.put(q.get("rental"), "OPEN");
        if (how.equals("lost")) { x.close(); return; }
        answer(x, 200, "OPEN");
    }
    public static void main(String[] args) throws Exception {
        var s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); s.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        s.createContext("/open", LockServer::open);
        s.createContext("/state", x -> answer(x, 200, opened.getOrDefault(query(x).get("rental"), "LOCKED")));
        s.start(); System.out.println("PORT " + s.getAddress().getPort()); System.out.flush();
    }
}
