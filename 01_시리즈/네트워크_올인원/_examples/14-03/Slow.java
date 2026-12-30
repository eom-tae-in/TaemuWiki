import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.Executors;

/** 주소에 적은 만큼 늦게 답해요. /look.css?1000 은 1초 뒤에 와요. HTML은 주소의 조각을 이어 붙여 만들어요. */
static final Path FONT = Path.of("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf");     // 이미지에 들어 있는 글꼴

void main() throws Exception {
    var server = HttpServer.create(new InetSocketAddress(8080), 0);
    server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
    server.createContext("/", x -> {
        String path = x.getRequestURI().getPath(), wait = x.getRequestURI().getQuery();
        String type = path.endsWith(".css") ? "text/css" : path.endsWith(".js") ? "text/javascript"
            : path.endsWith(".svg") ? "image/svg+xml" : path.endsWith(".ttf") ? "font/ttf" : "text/html; charset=utf-8";
        x.getResponseHeaders().set("Content-Type", type);
        x.getResponseHeaders().set("Cache-Control", "no-store");
        if (!type.startsWith("text/html")) {
            try { if (wait != null) Thread.sleep(Long.parseLong(wait)); } catch (InterruptedException e) { }
            byte[] body = path.endsWith(".ttf") ? Files.readAllBytes(FONT) : Files.readAllBytes(Path.of("/lab/pages" + path));
            x.sendResponseHeaders(200, body.length); x.getResponseBody().write(body);
        } else {
            x.sendResponseHeaders(200, 0);                                   // 길이를 정하지 않고 나눠 보내요
            for (String part : Files.readString(Path.of("/lab/pages" + path)).split("<!-- 1초 뒤 -->")) {
                x.getResponseBody().write(part.getBytes()); x.getResponseBody().flush();
                try { if (!part.contains("</html>")) Thread.sleep(1000); } catch (InterruptedException e) { }
            }
        }
        x.close();
    });
    server.start();
}
