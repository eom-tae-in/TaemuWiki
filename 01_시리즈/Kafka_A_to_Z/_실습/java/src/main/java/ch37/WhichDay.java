package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.kstream.internals.TimeWindow;
import org.apache.kafka.streams.processor.TimestampExtractor;
import org.apache.kafka.streams.state.*;

/** 같은 반납 네 건을 세 가지 "하루"로 세요. */
public class WhichDay {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(SEOUL);

    // #region extractor
    /** 값에 적힌 반납 시각을 써요. 값은 "E3 2026-12-01T23:59:58+09:00" */
    public static class ReturnedAt implements TimestampExtractor {
        @Override
        public long extract(ConsumerRecord<Object, Object> r, long partitionTime) {
            return returnedAt((String) r.value()).toEpochMilli();
        }
    }
    static Instant returnedAt(String value) {
        return OffsetDateTime.parse(value.split(" ")[1]).toInstant();
    }
    // #endregion

    // #region input
    /** 대여, 반납한 시각, 토픽에 도착한 시각 */
    static final String[][] INPUT = {
        {"A:R1", "2026-12-01T08:30:00+09:00", "2026-12-01T08:30:01+09:00"},
        {"A:R2", "2026-12-01T12:00:00+09:00", "2026-12-01T12:00:01+09:00"},
        {"A:R3", "2026-12-01T23:59:58+09:00", "2026-12-02T00:00:06+09:00"},
        {"A:R4", "2026-12-02T00:10:00+09:00", "2026-12-02T00:10:01+09:00"}};
    // #endregion

    // #region ways
    /** how는 어느 시각을 쓸지, day는 하루를 어디서 자를지예요. */
    static Topology count(Consumed<String, String> how, Windows<TimeWindow> day) {
        var b = new StreamsBuilder();
        b.stream("returns", how)
         .groupBy((ride, event) -> ride.split(":")[0])
         .windowedBy(day)
         .count(Materialized.<String, Long, WindowStore<Bytes, byte[]>>
                 as("days").withRetention(Duration.ofDays(7)));
        return b.build();
    }
    // #endregion

    // #region date
    /** 창 대신 서울 날짜를 열쇠에 넣어요. 창이 없으니 닫히지도 않아요. */
    static Topology byDate() {
        var b = new StreamsBuilder();
        b.<String, String>stream("returns")
         .groupBy((ride, event) -> ride.split(":")[0] + "|"
                 + returnedAt(event).atZone(SEOUL).toLocalDate())
         .count(Materialized.as("dates"));
        return b.build();
    }
    // #endregion

    public static void main(String[] args) {
        // #region three
        var arrived = Consumed.<String, String>with(null, null); // 레코드의 시각
        var returned = Consumed.<String, String>with(new ReturnedAt());
        var kafkaDay = TimeWindows.ofSizeWithNoGrace(Duration.ofDays(1));
        var seoulDay = new KoreanDay(Duration.ZERO);

        show("도착한 시각, 서울의 하루", count(arrived, seoulDay));
        show("반납한 시각, Kafka의 하루 창", count(returned, kafkaDay));
        show("반납한 시각, 서울의 하루", count(returned, seoulDay));
        // #endregion
        try (var d = driver(byDate())) { feed(d); say("[날짜를 열쇠에 넣음]"); dump(d.<String, Long>getKeyValueStore("dates")).forEach((k, n) -> say("  %s  %d건", k, n)); }
    }
    static void show(String what, Topology t) {
        try (var d = driver(t)) {
            feed(d); say("[%s]", what);
            try (var it = d.<String, Long>getWindowStore("days").all()) { it.forEachRemaining(kv -> say("  %s ~ %s  %d건", SHORT.format(kv.key.window().startTime()), SHORT.format(kv.key.window().endTime()), kv.value)); }
        }
    }
    static void feed(TopologyTestDriver d) { for (var r : INPUT) in(d, "returns").pipeInput(r[0], "E" + r[0].charAt(3) + " " + r[1], OffsetDateTime.parse(r[2]).toInstant()); }
}
