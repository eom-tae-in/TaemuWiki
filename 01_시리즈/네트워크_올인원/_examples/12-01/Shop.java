import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** 로그인한 사람을 세 가지 방법으로 기억해 보고, 다음 요청에서 어느 것이 맞는지 견줘요. */
public class Shop {
    static final String NAME = System.getenv("NAME");                              // app1 또는 app2
    static final Map<InetSocketAddress, String> byConnection = new ConcurrentHashMap<>();
    static final Map<String, String> byMemory = new ConcurrentHashMap<>();

    public static void main(String[] args) throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 50);
        server.createContext("/login", Shop::login);
        server.createContext("/me", Shop::me);
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
    }

    static void login(HttpExchange x) throws java.io.IOException {
        String user = x.getRequestURI().getQuery();                                // POST /login?mina
        byConnection.put(x.getRemoteAddress(), user);                              // 1) 이 연결은 mina다
        String id = UUID.randomUUID().toString().substring(0, 8);
        byMemory.put(id, user);                                                    // 2) 이 번호는 mina다 (이 서버만 알아요)
        x.getResponseHeaders().add("Set-Cookie", "sid=" + id);
        x.getResponseHeaders().add("Set-Cookie", "card=" + user + "." + sign(user)); // 3) 이름과 서명을 손님이 들고 다녀요
        reply(x, NAME + ": " + user + " 로그인\n");
    }

    static void me(HttpExchange x) throws java.io.IOException {
        String cookie = Objects.toString(x.getRequestHeaders().getFirst("Cookie"), "");
        String sid = "", card = "";
        for (String c : cookie.split("; ")) {
            if (c.startsWith("sid=")) sid = byMemory.getOrDefault(c.substring(4), "");
            if (c.startsWith("card=")) {
                String[] p = c.substring(5).split("\\.", 2);
                if (p.length == 2 && sign(p[0]).equals(p[1])) card = p[0];           // 서명이 맞을 때만 믿어요
            }
        }
        String line = byConnection.getOrDefault(x.getRemoteAddress(), "");
        reply(x, "%s  연결: %s  서버의 기억: %s  요청에 담긴 것: %s%n".formatted(NAME, or(line), or(sid), or(card)));
    }

    static String or(String s) { return s.isEmpty() ? "모름" : s; }

    static String sign(String text) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(System.getenv("SECRET").getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(text.getBytes(StandardCharsets.UTF_8))).substring(0, 16);
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    static void reply(HttpExchange x, String text) throws java.io.IOException {
        byte[] b = text.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        x.sendResponseHeaders(200, b.length);
        try (var out = x.getResponseBody()) { out.write(b); }
    }
}
