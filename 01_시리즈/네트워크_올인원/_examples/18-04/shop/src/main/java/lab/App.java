package lab;

import com.sun.net.httpserver.HttpServer;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.*;
import java.util.concurrent.*;
import org.apache.catalina.connector.Connector;
import org.apache.coyote.AbstractProtocol;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.tomcat.ConfigurableTomcatWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.web.bind.annotation.*;

/** PART 18의 여러 장이 함께 쓰는 자전거 가게. 8080은 가게, 9000은 Tomcat의 속을 보여 주는 창이에요 */
@SpringBootApplication
@RestController
public class App {
    public static void main(String[] args) { SpringApplication.run(App.class, args); }

    static String me() { return Thread.currentThread().isVirtual() ? "가상 " + Thread.currentThread().getName() : Thread.currentThread().getName(); }

    @GetMapping("/bikes/{id}") Map<String, Object> bike(@PathVariable int id) { return Map.of("id", id, "name", "roadster"); }
    @GetMapping("/who") String who() { return me() + "\n"; }
    @GetMapping("/slow") String slow(@RequestParam int ms) throws InterruptedException { Thread.sleep(ms); return "ok\n"; }           // 느린 DB 흉내
    @GetMapping("/cpu") String cpu() { return work() + "\n"; }                                                                          // 기다림 없이 계산만 해요
    static long work() { long x = 1; for (int i = 0; i < 50_000_000; i++) x = x * 6364136223846793005L + 1442695040888963407L; return x; }
    @GetMapping("/later") Callable<String> later(@RequestParam int ms) { String first = me(); return () -> { Thread.sleep(ms); return "받은 스레드 " + first + ", 일한 스레드 " + me() + "\n"; }; }
    @PostMapping("/upload") String upload(HttpServletRequest q) throws IOException { return q.getInputStream().readAllBytes().length + "바이트\n"; }
    @GetMapping("/big") void big(@RequestParam int mb, HttpServletResponse a) throws IOException { var o = a.getOutputStream(); for (int i = 0; i < mb * 100; i++) o.write(new byte[10_000]); }
    @GetMapping("/inside") String inside() {                                                                                          // 여기까지 온 길
        var out = new ArrayList<String>();
        for (var f : Thread.currentThread().getStackTrace()) { String c = f.getClassName().replaceAll(".*\\.", "") + "." + f.getMethodName(); if (out.isEmpty() || !out.getLast().equals(c)) out.add(c); }
        return String.join("\n", out.reversed()) + "\n";
    }

    @Bean WebServerFactoryCustomizer<ConfigurableTomcatWebServerFactory> window() { return f -> f.addConnectorCustomizers(App::open); }
    static void open(Connector c) {
        try {
            var http = HttpServer.create(new InetSocketAddress(9000), 0);
            http.createContext("/", x -> {
                var p = (AbstractProtocol<?>) c.getProtocolHandler(); String t = p.getExecutor() instanceof org.apache.tomcat.util.threads.ThreadPoolExecutor e
                    ? "작업 스레드 %d개 중 %d개가 바쁨, 줄 선 요청 %d".formatted(e.getPoolSize(), e.getActiveCount(), e.getQueue().size()) : "작업 스레드 묶음 없음";
                byte[] b = "연결 %d, %s\n".formatted(p.getConnectionCount(), t).getBytes(); x.sendResponseHeaders(200, b.length); x.getResponseBody().write(b); x.close();
            });
            http.start();
        } catch (IOException e) { throw new RuntimeException(e); }
    }
}
