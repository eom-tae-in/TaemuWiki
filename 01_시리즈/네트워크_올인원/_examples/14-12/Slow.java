import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 일부러 느리게 답하는 API. /api/bikes?wait=300 은 300ms 동안 DB를 읽은 셈 치고, size=1000 은 답을 1,000KB로 채워요 */
void main() throws Exception {
    var server = HttpServer.create(new InetSocketAddress(8080), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.createContext("/", x -> { try (x) {
        int wait = number(x, "wait"), size = number(x, "size"), cut = number(x, "cut"); rest(wait);
        byte[] body = ("{\"memo\":\"" + "a".repeat(size * 1000) + "\"}").getBytes();
        x.getResponseHeaders().set("Content-Type", "application/json");
        x.getResponseHeaders().set("Server-Timing", "db;dur=" + wait);        // 서버가 쓴 시간을 브라우저에 알려요
        x.sendResponseHeaders(200, body.length + cut);                              // cut만큼 모자라게 보내고 끊어요
        x.getResponseBody().write(body); if (cut > 0) { x.getResponseBody().flush(); rest(100); } } });
    server.start();
}
static void rest(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { } }
static int number(HttpExchange x, String name) {
    var m = java.util.regex.Pattern.compile("(?:^|&)" + name + "=(\\d+)").matcher("" + x.getRequestURI().getQuery());
    return m.find() ? Integer.parseInt(m.group(1)) : 0;
}
