package gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {"management.server.port=0", "gateway.payment=http://localhost:1", "gateway.barista=http://localhost:1",
        "spring.http.clients.read-timeout=1s"})                           // 결제와 바리스타는 꺼져 있어요
class RoutesTest {
    private static final HttpServer cafe = cafe();
    private final HttpClient http = HttpClient.newHttpClient();
    @LocalServerPort int port;

    @DynamicPropertySource
    static void cafeUrl(DynamicPropertyRegistry registry) {
        registry.add("gateway.cafe", () -> "http://localhost:" + cafe.getAddress().getPort());
    }

    @AfterAll
    static void stop() {
        cafe.stop(0);
    }

    @Test
    void 결제가_꺼져도_카페는_답하고_결제는_503이라고_말한다() throws Exception {
        assertThat(send("GET", "/api/menus").body()).isEqualTo("카페: GET /api/menus");
        assertThat(send("GET", "/api/payments/1")).satisfies(r -> {
            assertThat(r.statusCode()).isEqualTo(503);
            assertThat(r.headers().firstValue("Retry-After")).hasValue("10");
            assertThat(r.body()).contains("주문은 안전해요");
        });
    }

    @Test
    void 로그인은_1분에_다섯_번까지() {
        assertThat(IntStream.range(0, 7).map(i -> send("POST", "/login").statusCode())).containsExactly(200, 200, 200, 200, 200, 429, 429);
        assertThat(send("GET", "/login").statusCode()).isEqualTo(200);    // 화면을 여는 건 세지 않아요
    }

    @Test
    void 꺼진_곳으로_가면_503이라고_말한다() {
        assertThat(send("GET", "/api/chats/1")).satisfies(r -> {
            assertThat(r.statusCode()).isEqualTo(503);
            assertThat(r.body()).contains("잠시 쉬고 있어요");
        });
    }

    @Test
    void 천천히_흘러오는_답은_끊지_않는다() {
        assertThat(send("GET", "/drip").body()).isEqualTo("1234");        // 0.5초마다 한 글자씩, 모두 2초. 제한은 1초예요
    }

    private HttpResponse<String> send(String method, String path) {
        try {
            return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                    .method(method, HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer cafe() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(0), 0);
            server.createContext("/", exchange -> {
                byte[] body = ("카페: " + exchange.getRequestMethod() + " " + exchange.getRequestURI()).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.createContext("/drip", exchange -> {
                exchange.sendResponseHeaders(200, 0);
                for (String letter : List.of("1", "2", "3", "4")) {
                    pause();
                    exchange.getResponseBody().write(letter.getBytes(StandardCharsets.UTF_8));
                    exchange.getResponseBody().flush();
                }
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(500);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
