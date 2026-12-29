package modutta.events;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.OffsetDateTime;
import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** "반납됐다"는 사건 하나. 받는 쪽마다 필요한 것만 꺼내 써요. */
public record RideReturned(UUID eventId, String tenant, long ride, String user, OffsetDateTime returnedAt, String bodyHash) {
    // #region read
    /** 모르는 종류면 비어 있고, 우리가 아는 종류인데 못 읽으면 예외예요. */
    public static Optional<RideReturned> read(JsonMapper json, String body) {
        JsonNode e = json.readTree(body);
        if (!"ride.returned".equals(e.required("type").asString())) return Optional.empty();
        JsonNode d = e.required("data");
        return Optional.of(new RideReturned(UUID.fromString(e.required("event_id").asString()),
            e.required("tenant_id").asString(),
            Long.parseLong(d.required("ride_id").asString().substring(1)),
            d.required("user_id").asString(),
            OffsetDateTime.parse(d.required("returned_at").asString()), hash(d.toString())));
    }
    // #endregion
    static String hash(String body) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(body.getBytes(StandardCharsets.UTF_8))).substring(0, 16); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
