package reward;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.util.List;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;

/** 답하는 쪽의 계약 시험과 원장의 규칙. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AnswerTest {
    static final JsonMapper JSON = new JsonMapper(); static final Path SAMPLES = Path.of("../contracts");
    @Value("${local.server.port}") int port; @Autowired Ledger ledger;
    @BeforeEach void mine() { ledger.reset(); ledger.turn("A", true, 2, List.of()); }

    private HttpResponse<String> post(String body) throws Exception { return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/returns")).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString()); }
    private String sample(String name) throws Exception { return Files.readString(SAMPLES.resolve(name)); }

    @Test void 이판_견본에도_견본의_답을_해요() throws Exception { assertEquals(JSON.readTree(sample("answer-v2.json")), JSON.readTree(post(sample("return-v2.json")).body())); }
    @Test void 대상_외와_모름은_다른_답이에요() throws Exception { assertTrue(post(sample("return-v2.json").replace("S1", "S2")).body().contains("NOT_ELIGIBLE")); assertTrue(post(sample("return-v2.json").replace("\"S1\"", "null").replace("E1", "E2")).body().contains("NEEDS_STATION")); }
    @Test void 일판으로_오월을_물으면_준_척하지_않아요() throws Exception { var a = post(sample("return-v1.json").replace("03-31T", "05-31T")); assertEquals(422, a.statusCode()); assertTrue(a.body().contains("NEEDS_V2")); assertEquals(0, ledger.lines("A").size()); }
    @Test void 견본의_부탁에_견본의_답을_해요() throws Exception { assertEquals(JSON.readTree(sample("answer-v1.json")), JSON.readTree(post(sample("return-v1.json")).body())); }
    @Test void 사월의_반납은_350점이에요() throws Exception { assertTrue(post(sample("return-v1.json").replace("14:59:59.999", "15:00:00")).body().contains("\"points\":350")); }
    @Test void 모르는_칸이_더_있어도_읽어요() throws Exception { assertEquals(200, post(sample("return-v1.json").replace("\"epoch\"", "\"color\": \"red\", \"epoch\"")).statusCode()); }
    @Test void 모르는_판은_422로_돌려보내요() throws Exception { assertEquals(422, post(sample("return-v1.json").replace("\"schemaVersion\": 1", "\"schemaVersion\": 9")).statusCode()); }
    @Test void 같은_소식이_또_와도_한_줄이에요() throws Exception { post(sample("return-v1.json")); var again = post(sample("return-v1.json")); assertTrue(again.body().contains("SEEN_EVENT")); assertEquals(1, ledger.lines("A").size()); }
    @Test void 같은_지급의_내용이_다르면_409예요() throws Exception { post(sample("return-v1.json")); assertEquals(409, post(sample("return-v1.json").replace("E1", "E2").replace("U1", "U2")).statusCode()); }
    @Test void 내_차례가_아니면_423이에요() throws Exception { ledger.turn("A", false, 3, List.of()); assertEquals(423, post(sample("return-v1.json")).statusCode()); }
}
