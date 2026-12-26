package lab;

import java.net.URI;
import java.net.http.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.beans.factory.annotation.Value;
import static org.junit.jupiter.api.Assertions.*;

/** 통합 시험: 진짜 설정 파일로 앱을 켜고 HTTP로 물어요. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MapServerTest {
    @Value("${local.server.port}") int port;

    @Test void answersOverHttp() throws Exception {
        var uri = URI.create("http://localhost:" + port + "/api/bikes/B17");
        var res = HttpClient.newHttpClient().send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode());
        assertTrue(res.body().contains("AVAILABLE"));
    }
}
