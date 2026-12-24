package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import java.util.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.KeyValueStore;

/** 같은 세 줄을 KStream과 KTable로 읽어요. 가운데는 글자 "null", 끝은 진짜 빈 값이에요. */
public class StreamOrTable {
    public static void main(String[] args) throws Exception {
        List<String> passed = new ArrayList<>();
        // #region both
        var b = new StreamsBuilder();
        b.<String, String>stream("as-stream")              // 사건의 줄
         .peek((bike, state) -> passed.add(state))
         .groupByKey().count(Materialized.as("stream-count"));

        b.<String, String>table("as-table", Materialized.as("bikes"))  // 최신 상태
         .groupBy((bike, state) -> KeyValue.pair("칸", state))
         .count(Materialized.as("table-count"));
        // #endregion
        try (var d = driver(b.build())) {
            say("%s%s%s%s", wide("넣은 값", 18), wide("KStream이 센 수", 18), wide("KTable의 칸", 18), "KTable이 센 수");
            for (String v : new String[] {"반납됨", "null", null}) {
                in(d, "as-stream").pipeInput("A:B17", v); in(d, "as-table").pipeInput("A:B17", v);
                say("%s%s%s%s", wide(v == null ? "빈 값(null)" : "\"" + v + "\"", 18), wide(d.<String, Long>getKeyValueStore("stream-count").get("A:B17"), 18),
                        wide(d.<String, String>getKeyValueStore("bikes").get("A:B17") instanceof String s ? "\"" + s + "\"" : "없음", 18), d.<String, Long>getKeyValueStore("table-count").get("칸"));
            }
            say("KStream의 peek에 온 것 %s%n", passed);
        }

        // 진짜 브로커에서: 저장소에서 지워진 때와 변경 기록 토픽에서 지워진 때
        String app = group("bikes"), topic = topic("bikes", 1);
        var t = new StreamsBuilder();
        // #region changelog
        // 변경 기록 토픽의 청소를 자주 돌게 해요(실습용)
        var quick = Map.of("segment.ms", "100", "min.cleanable.dirty.ratio", "0.01",
                "delete.retention.ms", "0", "max.compaction.lag.ms", "500");
        t.table(topic, Materialized
                .<String, String, KeyValueStore<Bytes, byte[]>>as("bikes")
                .withKeySerde(Serdes.String()).withValueSerde(Serdes.String())
                .withLoggingEnabled(quick));
        // #endregion
        try (var s = run(t.build(), app); var p = producer()) {
            String log = app + "-bikes-changelog";
            for (String v : new String[] {"8 대여 중", "9 반납됨", null}) send(p, topic, 0, "A:B17", v);
            await(20, "저장소에서 사라지기", () -> store(s, "bikes").get("A:B17") == null && lines(log).size() == 3);
            long gone = System.nanoTime();
            say("저장소에 물으면 A:B17 = %s, 변경 기록 토픽에는 %d줄 %s", store(s, "bikes").get("A:B17"), lines(log).size(), lines(log));
            int[] n = {0};
            await(60, "브로커의 청소", () -> { send(p, topic, 0, "roll", "" + n[0]++); Thread.sleep(300); return lines(log).isEmpty(); });
            say("브로커가 청소한 뒤에야 %d줄 (%.1f초 뒤)", lines(log).size(), (System.nanoTime() - gone) / 1e9);
        }
    }
    static List<String> lines(String log) { return all(log).stream().filter(r -> r.key().equals("A:B17")).map(r -> r.value() == null ? "빈 값" : r.value()).toList(); }
}
