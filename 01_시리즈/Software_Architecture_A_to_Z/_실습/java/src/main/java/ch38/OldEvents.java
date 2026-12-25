package ch38;

import static kit.Kit.*;

import java.util.List;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** 옛 모양의 이벤트와 옛 정책. 오늘의 코드로 이력을 다시 읽어요. */
public class OldEvents {
    static final JsonMapper JSON = JsonMapper.builder().build();
    static final List<String> STREAM = List.of(
            "{\"v\":1,\"type\":\"Granted\",\"at\":\"2026-03-31T14:59:59.999Z\",\"point\":200}",
            "{\"v\":2,\"type\":\"Granted\",\"at\":\"2026-04-02T01:00:00Z\",\"points\":300,\"policy\":\"v2\"}");

    //#region up
    /** 저장된 것은 고치지 않아요. 읽을 때 오늘의 모양으로 바꿔요. */
    static JsonNode upcast(String saved) {
        var e = (ObjectNode) JSON.readTree(saved);
        if (e.get("v").intValue() == 1) {
            e.put("v", 2).put("points", e.remove("point").intValue());
            e.put("policy", "v1");              // v1 시절에는 정책이 하나뿐이었어요
        }
        return e;
    }
    //#endregion
    //#region replay
    /** 그때 정한 결과를 읽어요. */
    static int recorded(JsonNode e) { return e.get("points").intValue(); }

    /** 오늘의 규칙으로 다시 계산해요. 오늘 코드에는 새 정책만 남아 있어요. */
    static int recalculated(JsonNode e) { return 300; }
    //#endregion

    public static void main(String[] args) {
        say("[옛 모양을 그대로 읽으면]"); say("  " + attempt(() -> STREAM.stream().map(JSON::readTree).mapToInt(OldEvents::recorded).sum()).replaceAll(":.*", ": points 칸이 없음"));
        say(""); say("[읽을 때 모양을 바꾸면]"); STREAM.stream().map(OldEvents::upcast).forEach(e -> say("  정책 " + e.get("policy").stringValue() + ", " + e.get("points").intValue() + "점"));
        say(""); say("[지금 잔액. 1,000점에서 시작]");
        say("  그때 정한 점수를 읽으면      %,d점", 1000 + STREAM.stream().map(OldEvents::upcast).mapToInt(OldEvents::recorded).sum());
        say("  오늘 규칙으로 다시 계산하면  %,d점", 1000 + STREAM.stream().map(OldEvents::upcast).mapToInt(OldEvents::recalculated).sum());
    }
}
