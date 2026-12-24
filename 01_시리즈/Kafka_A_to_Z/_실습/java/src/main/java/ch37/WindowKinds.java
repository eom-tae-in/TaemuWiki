package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.util.*;
import java.util.function.Consumer;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 같은 네 건을 네 가지 창으로 세요. */
public class WindowKinds {
    static final Duration TEN = Duration.ofMinutes(10), FIVE = Duration.ofMinutes(5);
    static <S extends org.apache.kafka.streams.processor.StateStore> Materialized<String, Long, S> kept() { return Materialized.<String, Long, S>as("w").withRetention(Duration.ofDays(1)); }   // 결과를 볼 수 있게 하루 보관해요
    // #region kinds
    static void tumbling(KGroupedStream<String, String> g) {   // 겹치지 않는 10분
        g.windowedBy(TimeWindows.ofSizeWithNoGrace(TEN)).count(kept());
    }
    static void hopping(KGroupedStream<String, String> g) {    // 5분마다 새로 여는 10분
        g.windowedBy(TimeWindows.ofSizeWithNoGrace(TEN).advanceBy(FIVE))
         .count(kept());
    }
    static void session(KGroupedStream<String, String> g) {    // 5분 넘게 조용하면 끊기
        g.windowedBy(SessionWindows.ofInactivityGapWithNoGrace(FIVE))
         .count(kept());
    }
    // #endregion
    public static void main(String[] args) {
        say("넣은 것: 10:01, 10:04, 10:08, 10:17");
        show("겹치지 않는 창", WindowKinds::tumbling, false); show("겹치는 창", WindowKinds::hopping, false); show("세션 창", WindowKinds::session, true);
    }
    static void show(String what, Consumer<KGroupedStream<String, String>> kind, boolean session) {
        var b = new StreamsBuilder(); kind.accept(b.<String, String>stream("t").groupByKey());
        try (var d = driver(b.build())) {
            for (String m : List.of("01", "04", "08", "17")) in(d, "t").pipeInput("A", "x", OffsetDateTime.parse("2026-12-01T10:" + m + ":00+09:00").toInstant());
            var rows = new ArrayList<String>();
            if (session) try (var it = d.<String, Long>getSessionStore("w").fetch("A")) { it.forEachRemaining(kv -> rows.add(hm(kv.key.window().startTime()) + "~" + hm(kv.key.window().endTime()) + " " + kv.value + "건")); }
            else try (var it = d.<String, Long>getWindowStore("w").all()) { it.forEachRemaining(kv -> rows.add(hm(kv.key.window().startTime()) + "~" + hm(kv.key.window().endTime()) + " " + kv.value + "건")); }
            say("%s", what); for (String r : rows) say("  %s", r);
        }
    }
    static String hm(Instant i) { return i.atZone(KoreanDay.SEOUL).toLocalTime().toString(); }
}
