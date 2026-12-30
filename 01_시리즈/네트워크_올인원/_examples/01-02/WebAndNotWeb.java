import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;

/** 한 프로그램이 웹 서버(8080)와 웹이 아닌 시각 서버(7000)를 함께 열어요. JDK 25에서 실행했어요. */
public class WebAndNotWeb {
    public static void main(String[] args) throws IOException {
        HttpServer web = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        web.createContext("/time", exchange -> {
            byte[] body = (LocalTime.now().withNano(0) + "\n").getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (var out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        web.start();

        ServerSocket plain = new ServerSocket();
        plain.bind(new InetSocketAddress("127.0.0.1", 7000));
        System.out.println("웹: http://127.0.0.1:8080/time, 웹이 아닌 TCP: 127.0.0.1:7000");
        while (true) {
            try (Socket socket = plain.accept()) {           // 연결되면 시각 한 줄을 보내고 끊어요
                socket.getOutputStream().write((LocalTime.now().withNano(0) + "\n").getBytes(StandardCharsets.UTF_8));
            }
        }
    }
}
