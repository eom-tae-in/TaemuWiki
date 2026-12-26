import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.Executors;
import static java.nio.charset.StandardCharsets.UTF_8;

/** 앞문 뒤에 세우는 작은 앱(06장, 07장). java Echo.java 이름 포트
 *  받은 요청을 그대로 말해 주고, 늦게 답하거나 거절하라고 시킬 수 있어요. */
public class Echo {
    public static void main(String[] a) throws Exception {
        var name = a[0];
        var app = HttpServer.create(new InetSocketAddress("127.0.0.1", Integer.parseInt(a[1])), 0);
        app.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        app.createContext("/", x -> handle(name, x));
        app.start();
        System.out.println("ready");
    }

    //#region handle
    static void handle(String name, HttpExchange x) throws IOException {
        var path = x.getRequestURI().getPath();
        var ask = query(x.getRequestURI());
        var id = first(x, "X-Request-Id");
        long t0 = System.nanoTime();
        int code = Integer.parseInt(ask.getOrDefault("code", "200"));
        var sent = "못_전함";
        try {
            Thread.sleep(Long.parseLong(ask.getOrDefault("wait", "0")));   // 늦게 답하기
            if (path.startsWith("/api/none")) code = 404;                  // 앱에 없는 주소
            var body = (name + " 받은 주소=" + x.getRequestURI() + " Host=" + first(x, "Host")
                + " XFF=" + first(x, "X-Forwarded-For") + " 상대=" + x.getRemoteAddress().getAddress().getHostAddress()).getBytes(UTF_8);
            int parts = Integer.parseInt(ask.getOrDefault("drip", "0"));   // 조금씩 나눠 보내기
            x.sendResponseHeaders(code, parts == 0 ? body.length : 0);
            try (var out = x.getResponseBody()) {
                if (parts == 0) out.write(body);
                for (int i = 0; i < parts; i++) { out.write('.'); out.flush(); Thread.sleep(600); }
            }
            sent = "전함";
        } catch (InterruptedException e) { code = 0;
        } finally {                                                        // 못 전했어도 한 일은 적어요
            System.out.printf("%s %s %s %d %s %dms%n", name, id, path, code, sent, (System.nanoTime() - t0) / 1_000_000);
        }
    }
    //#endregion handle

    static String first(HttpExchange x, String key) { return Optional.ofNullable(x.getRequestHeaders().getFirst(key)).orElse("-"); }

    static Map<String, String> query(URI u) {
        var m = new HashMap<String, String>();
        if (u.getQuery() != null) for (var kv : u.getQuery().split("&")) { var p = kv.split("=", 2); m.put(p[0], p.length > 1 ? p[1] : ""); }
        return m;
    }
}
