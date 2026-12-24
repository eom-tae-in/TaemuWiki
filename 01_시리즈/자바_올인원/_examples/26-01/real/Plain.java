import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;

/** 비교 기준: 프레임워크 없이 JDK의 HttpServer만 */
public class Plain {
    public static void main(String[] args) throws Exception {
        HttpServer s = HttpServer.create(new InetSocketAddress(Integer.getInteger("port", 8080)), 0);
        s.createContext("/hello", ex -> {
            byte[] b = ("{\"message\":\"안녕 자바\",\"thread\":\"" + Thread.currentThread() + "\"}").getBytes("UTF-8");
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(200, b.length);
            ex.getResponseBody().write(b);
            ex.close();
        });
        s.start();
    }
}
