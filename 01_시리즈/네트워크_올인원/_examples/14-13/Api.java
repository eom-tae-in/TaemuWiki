import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 로그인과 장바구니만 있는 API. 어느 이름으로 불렸는지에 따라 쿠키와 CORS를 다르게 답해요 */
static final String FRONT = "https://www.example.com";

void main() throws Exception {
    var server = HttpServer.create(new InetSocketAddress(8080), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.createContext("/", x -> { try (x) {
        x.getRequestBody().readAllBytes();
        var ask = x.getRequestHeaders(); var tell = x.getResponseHeaders();
        String host = ask.getFirst("Host"), path = x.getRequestURI().getPath(), body = "{\"ok\":true}";
        if (!host.equals("www.example.com") && FRONT.equals(ask.getFirst("Origin"))) {      // 출처가 다를 때만 허락을 적어요
            tell.set("Access-Control-Allow-Origin", FRONT); tell.set("Access-Control-Allow-Credentials", "true"); tell.set("Vary", "Origin");
            if (x.getRequestMethod().equals("OPTIONS")) {
                tell.set("Access-Control-Allow-Methods", "GET, POST, PUT"); tell.set("Access-Control-Allow-Headers", "Content-Type");
                tell.set("Access-Control-Max-Age", "7200"); x.sendResponseHeaders(204, -1); return;
            }
        }
        if (path.equals("/login")) {
            String site = !host.endsWith(".example.net") ? "Lax" : "part".equals(x.getRequestURI().getQuery()) ? "None; Partitioned" : "None";
            tell.set("Set-Cookie", "sid=mina; Path=/; HttpOnly; Secure; SameSite=" + site);
        }
        if (path.equals("/me")) body = "{\"name\":\"" + (("" + ask.getFirst("Cookie")).contains("sid=mina") ? "mina" : "손님") + "\"}";
        tell.set("Content-Type", "application/json"); byte[] b = body.getBytes(); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b);
    } });
    server.start();
}
