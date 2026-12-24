package bike.reward;

import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** 글자를 이벤트로 바꾸면서 계약을 확인해요. */
@Component
public class RewardReader {
    /** 다시 받아도 고쳐지지 않는 메시지예요. */
    public static class BadEvent extends RuntimeException { public BadEvent(String why) { super(why); } }

    private final JsonMapper json;
    public RewardReader(JsonMapper json) { this.json = json; }

    // #region read
    public RewardEvent read(String text) {
        JsonNode n = parse(text);
        int schema = number(n, "schema");
        if (schema != 1) throw new BadEvent("모르는 버전 " + schema);   // 짐작하지 않아요
        int points = number(n, "points");
        if (points < 1 || points > 1_000)               // 단위가 바뀌면 여기서 걸려요
            throw new BadEvent("points: 범위 밖 " + points);
        return new RewardEvent(text(n, "eventId"), schema, text(n, "tenant"),
                text(n, "rideId"), text(n, "rider"), text(n, "rule"), points);
    }
    private static int number(JsonNode n, String name) {
        if (!n.path(name).isInt()) throw new BadEvent(name + ": 정수가 아님");
        return n.get(name).intValue();
    }
    // #endregion
    private JsonNode parse(String text) {
        try { return json.readTree(text); } catch (JacksonException e) { throw new BadEvent("JSON이 아님"); }
    }
    private static String text(JsonNode n, String name) {
        if (!n.path(name).isString() || n.get(name).stringValue().isBlank()) throw new BadEvent(name + ": 없음");
        return n.get(name).stringValue();
    }
}
