package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.util.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.WindowStore;

/** 앱의 시계는 파티션마다 따로 가요. 조용한 파티션에서는 하루가 안 끝나요. */
public class QuietPartition {
    // #region topology
    static Topology daily(String topic, String out) {
        var b = new StreamsBuilder();
        b.<String, String>stream(topic)                     // 열쇠가 지역이에요
         .groupByKey()
         .windowedBy(new KoreanDay(Grace.WAIT))
         .count(Materialized.<String, Long, WindowStore<Bytes, byte[]>>
                 as("days").withKeySerde(Serdes.String()))
         .suppress(Suppressed.untilWindowCloses(
                 Suppressed.BufferConfig.unbounded()))
         .toStream((day, n) -> day.key() + "|" + Grace.date(day.window().startTime()))
         .filter((day, n) -> !day.startsWith("시계"))        // 시계용 줄은 버려요
         .mapValues(n -> n + "건")
         .to(out);
        return b.build();
    }
    // #endregion

    static final String[][] INPUT = {{"A", "2026-12-01T10:00:00+09:00"}, {"B", "2026-12-01T11:00:00+09:00"}, {"A", "2026-12-01T12:00:00+09:00"}, {"A", "2026-12-02T00:20:00+09:00"}};

    public static void main(String[] args) throws Exception {
        try (var d = driver(daily("in", "out"))) {
            for (var r : INPUT) in(d, "in").pipeInput(r[0], "x", at(r[1]));
            say("%s%s", wide("TopologyTestDriver(파티션 하나)", 40), out(d, "out").readKeyValuesToList().stream().map(r -> r.key + " " + r.value).toList());
        }
        String topic = topic("by-region", 2, "retention.ms=-1"), out = topic("closed", 1, "retention.ms=-1"), app = group("quiet");    // 시각이 12월 1일이라, 기본 7일이면 브로커가 지울 수 있어요
        try (var p = producer(); var s = run(daily(topic, out), app)) {
            for (var r : INPUT) put(p, topic, r[0].equals("A") ? 0 : 1, r[0], r[1]);
            await(20, "읽기", () -> caught(app, topic)); Thread.sleep(3000);
            say("%s%s", wide("진짜 브로커(A는 0번, B는 1번)", 40), rows(out));
            // #region tick
            for (int partition = 0; partition < 2; partition++)     // 모든 파티션에
                put(p, topic, partition, "시계" + partition, "2026-12-02T00:21:00+09:00");
            // #endregion
            await(20, "읽기", () -> caught(app, topic) && all(out).size() >= 2);
            say("%s%s", wide("파티션마다 시계용 줄을 하나씩 보낸 뒤", 40), rows(out));
        }
    }
    static List<String> rows(String out) { return all(out).stream().map(r -> r.key() + " " + r.value()).toList(); }
    static Instant at(String t) { return OffsetDateTime.parse(t).toInstant(); }
    static void put(KafkaProducer<String, String> p, String topic, int partition, String key, String time) throws Exception { p.send(new ProducerRecord<>(topic, partition, at(time).toEpochMilli(), key, "x")).get(); }
}
