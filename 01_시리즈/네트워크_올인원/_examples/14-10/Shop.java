import com.sun.net.httpserver.*;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 같은 자전거 화면을 세 가지 방법으로 줘요. DB에서 읽는 데 100ms가 걸린다고 해요 */
static final String HEAD = "<!doctype html><html lang=ko><meta charset=utf-8><link rel=icon href='data:,'><title>자전거</title>"
    + "<script src=/app.js defer></script>", FRAME = "<body><header elementtiming=frame>자전거 가게</header><main>";

static String bike(String id) {                                             // 100ms 걸리는 조회
    try { Thread.sleep(100); } catch (InterruptedException e) { }
    return "{\"id\":\"" + id + "\",\"name\":\"산악 자전거 " + id + "\"}";
}
static String card(String json) { return "<h1 elementtiming=bike>" + json.replaceAll(".*\"name\":\"(.*?)\".*", "$1") + "</h1>"; }

static void send(HttpExchange x, String type, String... parts) throws IOException {
    x.getResponseHeaders().set("Content-Type", type); x.sendResponseHeaders(200, 0);
    for (String part : parts) { x.getResponseBody().write(part.getBytes()); x.getResponseBody().flush(); }
}

void main() throws Exception {
    var server = HttpServer.create(new InetSocketAddress(8080), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    String html = "text/html; charset=utf-8", end = "</main></body></html>";
    server.createContext("/api/", x -> { try (x) { send(x, "application/json", bike(last(x))); } });
    server.createContext("/ssr/", x -> { try (x) { send(x, html, HEAD + FRAME + card(bike(last(x))) + end); } });
    server.createContext("/stream/", x -> { try (x) {                       // 틀부터 보내고, 조회가 끝나면 이어서 보내요
        send(x, html, HEAD + FRAME); x.getResponseBody().write((card(bike(last(x))) + end).getBytes()); } });
    server.start();
}
static String last(HttpExchange x) { String p = x.getRequestURI().getPath(); return p.substring(p.lastIndexOf('/') + 1); }
