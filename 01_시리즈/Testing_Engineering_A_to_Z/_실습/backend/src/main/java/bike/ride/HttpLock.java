package bike.ride;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.*;
import java.util.Map;

/** 진짜 HTTP로 장치와 말해요. 답이 없거나 끊기면 "모름"이에요. */
@Component @Profile("ride")
class HttpLock implements Lock {
    private final HttpClient http = HttpClient.newHttpClient();
    private final URI device;
    private final Duration wait;
    private final JsonMapper json;
    HttpLock(@Value("${device.url}") URI device, @Value("${device.wait-ms}") long waitMs, JsonMapper json) { this.device = device; this.wait = Duration.ofMillis(waitMs); this.json = json; }

    @Override public Told open(String command, String bikeId) {
        String body = json.writeValueAsString(Map.of("commandId", command, "bikeId", bikeId, "action", "OPEN"));
        return tell(HttpRequest.newBuilder(device.resolve("/commands")).header("Content-Type", "application/json").POST(BodyPublishers.ofString(body)));
    }
    @Override public Told ask(String command) { return tell(HttpRequest.newBuilder(device.resolve("/commands/" + command)).GET()); }

    private Told tell(HttpRequest.Builder request) {
        try {
            var reply = http.send(request.timeout(wait).build(), BodyHandlers.ofString());
            if (reply.statusCode() != 200) return Told.UNKNOWN;
            JsonNode n = json.readTree(reply.body());
            return n.path("result").asString("").equals("OPENED") ? new Told(OffsetDateTime.parse(n.get("openedAt").asString()).toEpochSecond()) : Told.UNKNOWN;
        } catch (IOException noAnswer) {
            return Told.UNKNOWN;                        // 닿았는지, 열렸는지 몰라요
        } catch (InterruptedException e) { Thread.currentThread().interrupt(); return Told.UNKNOWN; }
    }
}
