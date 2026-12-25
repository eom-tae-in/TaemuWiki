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

    private String say(String method, String path, String body) throws Exception { return say("U1", method, path, body); }
    private String say(String who, String method, String path, String body) throws Exception {
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).header("Content-Type", "application/json").header("Authorization", "Bearer lab-A-" + who).header("Idempotency-Key", "K1").method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body)).build();
        return HttpClient.newHttpClient().send(req, HttpResponse.BodyHandlers.ofString()).body();
    }
    private String rideUntil(String lockedAt) throws Exception { return rideUntil(lockedAt, null); }
    private String rideUntil(String lockedAt, String station) throws Exception {
        say("POST", "/lab/reset", null); say("POST", "/tenants/A/rentals", "{\"bike\":\"B17\"}"); say("POST", "/device/results", "{\"tenant\":\"A\",\"command\":\"C1\",\"outcome\":\"UNLOCKED\"}");
        say("POST", "/lab/clock", "{\"now\":\"" + lockedAt + "\"}");
        return say("POST", "/tenants/A/rentals/R1/returns", "{\"lockedAt\":\"" + lockedAt + "\"" + (station == null ? "" : ",\"station\":\"" + station + "\"") + "}");
    }
    private String status() throws Exception { relay.tick(); return say("GET", "/tenants/A/rentals/R1", null); }
    @Test void 반납은_먼저_끝나고_포인트는_뒤따라요() throws Exception {
        assertTrue(rideUntil("2026-03-31T14:59:59.999Z").contains("\"status\":\"PENDING\"")); relay.tick();
        assertTrue(say("GET", "/tenants/A/rentals/R1", null).contains("\"status\":\"PAID\""));
        assertTrue(say("GET", "/tenants/A/me/rewards", null).contains("\"balance\":1200"));
    }
    @Test void 사월의_반납은_350점이에요() throws Exception { rideUntil("2026-03-31T15:00:00Z"); relay.tick(); relay.tick(); assertTrue(say("GET", "/tenants/A/me/rewards", null).contains("\"balance\":1350")); }
    @Test void 오월에는_네_가지_답이_서로_달라요() throws Exception {
        assertTrue(rideUntil("2026-05-01T00:00:00Z", "S1").contains("PENDING")); assertTrue(status().contains("PAID"));
        rideUntil("2026-05-01T00:00:00Z", "S2"); assertTrue(status().contains("NOT_ELIGIBLE"));
        rideUntil("2026-05-01T00:00:00Z", null); assertTrue(status().contains("NEEDS_STATION"));
    }
    @Test void 모르던_대여소를_찾으면_규칙이_다시_정해요() throws Exception {
        rideUntil("2026-05-01T00:00:00Z", null); status();
        say("ops", "POST", "/ops/tenants/A/rentals/R1/station", "{\"station\":\"S1\",\"why\":\"카메라 기록\"}");
        assertTrue(status().contains("PAID")); relay.tick();
        assertTrue(say("GET", "/tenants/A/me/rewards", null).contains("\"balance\":1350"));
    }
    @Test void 알림이_고장_나도_지급은_끝나요() throws Exception {
        rideUntil("2026-03-31T14:59:59.999Z"); say("POST", "/lab/phone", "{\"down\":true}"); relay.tick();
        assertTrue(say("GET", "/tenants/A/rentals/R1", null).contains("\"status\":\"PAID\"")); assertEquals("[]", say("GET", "/lab/phone", null));
    }
}
