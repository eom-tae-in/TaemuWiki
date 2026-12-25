package proof;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import ride.RideApp;
import ride.delivery.Relay;

/** 켜진 앱에 HTTP로 말해요. 전달기는 시계 대신 시험이 직접 돌려요. */
@SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {"relay.every=3600000", "db.rental=jdbc:h2:mem:flow-rental;MODE=PostgreSQL;DB_CLOSE_DELAY=-1", "db.rewards=jdbc:h2:mem:flow-rewards;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
class FlowTest {
    @Value("${local.server.port}") int port; @Autowired Relay relay;

    private String say(String method, String path, String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("Content-Type", "application/json").header("Authorization", "Bearer lab-A-U1").header("Idempotency-Key", "K1").method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body)).build();
        return HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString()).body();
    }
    private String rideUntil(String lockedAt) throws Exception {
        say("POST", "/lab/reset", null); say("POST", "/tenants/A/rentals", "{\"bike\":\"B17\"}"); say("POST", "/device/results", "{\"tenant\":\"A\",\"command\":\"C1\",\"outcome\":\"UNLOCKED\"}");
        say("POST", "/lab/clock", "{\"now\":\"" + lockedAt + "\"}");
        return say("POST", "/tenants/A/rentals/R1/returns", "{\"lockedAt\":\"" + lockedAt + "\"}");
    }
    @Test void 반납은_먼저_끝나고_포인트는_뒤따라요() throws Exception {
        assertTrue(rideUntil("2026-03-31T14:59:59.999Z").contains("\"status\":\"PENDING\"")); relay.tick();
        assertTrue(say("GET", "/tenants/A/rentals/R1", null).contains("\"status\":\"PAID\""));
        assertTrue(say("GET", "/tenants/A/me/rewards", null).contains("\"balance\":1200"));
    }
    @Test void 사월의_반납은_350점이에요() throws Exception { rideUntil("2026-03-31T15:00:00Z"); relay.tick(); relay.tick(); assertTrue(say("GET", "/tenants/A/me/rewards", null).contains("\"balance\":1350")); }
    @Test void 알림이_고장_나도_지급은_끝나요() throws Exception {
        rideUntil("2026-03-31T14:59:59.999Z"); say("POST", "/lab/phone", "{\"down\":true}"); relay.tick();
        assertTrue(say("GET", "/tenants/A/rentals/R1", null).contains("\"status\":\"PAID\"")); assertEquals("[]", say("GET", "/lab/phone", null));
    }
}
