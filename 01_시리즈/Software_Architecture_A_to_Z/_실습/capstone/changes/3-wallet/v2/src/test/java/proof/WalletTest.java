package proof;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import ride.RideApp;

/** 지역을 넘는 지갑. 처음 잔액은 지역마다 1,000점이에요. 지역별 시험과 섞지 않아요. */
@SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"relay.every=3600000", "db.rental=jdbc:h2:mem:w-rental;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "db.rewards=jdbc:h2:mem:w-rewards;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "db.wallet=jdbc:h2:mem:w-wallet;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
class WalletTest {
    @Value("${local.server.port}") int port;
    @BeforeEach void reset() throws Exception { say("POST", "/lab/reset", "x", null, "x", null); }

    private HttpResponse<String> say(String method, String path, String account, String region, String key, String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("Content-Type", "application/json").header("Authorization", "Bearer " + account).header("Idempotency-Key", key).method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        if (region != null) req.header("Region-Authorization", "Bearer " + region);
        return HttpClient.newHttpClient().send(req.build(), HttpResponse.BodyHandlers.ofString());
    }
    private HttpResponse<String> link(String account, String region) throws Exception { return say("POST", "/accounts/me/links", account, region, "x", null); }

    @Test void 지역이_다른_U1_둘은_같은_사람이_아니에요() throws Exception {
        assertTrue(link("acct-P1", "lab-A-U1").body().contains("\"balance\":1000")); assertTrue(link("acct-P2", "lab-B-U1").body().contains("\"balance\":1000"));
        assertEquals(409, link("acct-P2", "lab-A-U1").statusCode());
    }
    @Test void 지역의_로그인이_없으면_묶지_않아요() throws Exception { assertEquals(401, link("acct-P1", null).statusCode()); }
    @Test void 쓴_포인트는_준_지역별로_남아요() throws Exception {
        link("acct-P1", "lab-A-U1"); link("acct-P1", "lab-B-U2"); var body = "{\"region\":\"B\",\"points\":1500}";
        var first = say("POST", "/accounts/me/uses", "acct-P1", null, "K1", body); assertTrue(first.body().contains("{\"source\":\"A\",\"points\":1000},{\"source\":\"B\",\"points\":500}"));
        assertEquals(first.body(), say("POST", "/accounts/me/uses", "acct-P1", null, "K1", body).body());
        assertEquals("[{\"from\":\"A\",\"to\":\"B\",\"points\":1000}]", say("GET", "/ops/tenants/A/settlement", "lab-A-ops", null, "x", null).body());
        assertEquals(409, say("POST", "/accounts/me/uses", "acct-P1", null, "K2", body).statusCode());
    }
}
