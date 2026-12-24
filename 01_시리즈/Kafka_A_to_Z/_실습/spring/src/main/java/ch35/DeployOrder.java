package ch35;

import static lab.Lab.*;

import java.util.*;
import java.util.function.Function;
import java.util.stream.IntStream;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** minutes(분)를 seconds(초)로 바꿔요. 누구를 먼저 배포하면 몇 건이 실패할까요? 토픽에 남은 옛것도 다시 읽어요. */
public class DeployOrder {
    static final JsonMapper JSON = JsonMapper.builder().build();
    interface Writer extends Function<Integer, Map<String, Object>> {}
    interface Reader { int minutes(JsonNode v); }

    // #region sides
    static final Writer
        OLD_WRITER  = m -> Map.of("minutes", m),
        BOTH_WRITER = m -> Map.of("minutes", m, "seconds", m * 60),
        NEW_WRITER  = m -> Map.of("seconds", m * 60);
    static final Reader
        OLD_READER  = v -> need(v, "minutes"),
        BOTH_READER = v -> v.has("seconds") ? v.get("seconds").asInt() / 60
                                            : need(v, "minutes"),
        NEW_READER  = v -> need(v, "seconds") / 60;

    static int need(JsonNode v, String field) {
        if (!v.has(field)) throw new IllegalArgumentException(field + " 칸이 없어요");
        return v.get(field).asInt();
    }
    // #endregion

    record Step(String what, Writer writer, Reader reader) {}

    public static void main(String[] args) throws Exception {
        run("보내는 쪽을 먼저 바꿈",
            new Step("둘 다 옛것", OLD_WRITER, OLD_READER), new Step("보내는 쪽만 새것", NEW_WRITER, OLD_READER), new Step("둘 다 새것", NEW_WRITER, NEW_READER));
        run("받는 쪽을 먼저 바꿈",
            new Step("둘 다 옛것", OLD_WRITER, OLD_READER), new Step("받는 쪽만 새것", OLD_WRITER, NEW_READER), new Step("둘 다 새것", NEW_WRITER, NEW_READER));
        run("넓히고, 옮기고, 좁히기",
            new Step("둘 다 옛것", OLD_WRITER, OLD_READER), new Step("보내는 쪽이 둘 다 적음", BOTH_WRITER, OLD_READER),
            new Step("받는 쪽이 둘 다 읽음", BOTH_WRITER, BOTH_READER), new Step("보내는 쪽이 새것만 적음", NEW_WRITER, BOTH_READER));
    }

    static void run(String what, Step... steps) throws Exception {
        String topic = topic("deploy", 1); int from = 0; say("[%s]", what);
        try (var p = producer()) {
            for (var s : steps) {
                for (int i = 0; i < 5; i++) send(p, topic, 0, "A:R" + i, JSON.writeValueAsString(s.writer.apply(40)));
                say("  %s실패 %d건", wide(s.what, 26), failures(topic, from, s.reader)); from += 5;
            }
        }
        say("  %s실패 %d건 / %d건%n", wide("처음부터 다시 읽기", 26), failures(topic, 0, steps[steps.length - 1].reader), from);
    }
    static long failures(String topic, int from, Reader reader) {
        return all(topic).stream().skip(from).filter(r -> { try { return reader.minutes(JSON.readTree(r.value())) != 40; } catch (Exception e) { return true; } }).count();
    }
}
