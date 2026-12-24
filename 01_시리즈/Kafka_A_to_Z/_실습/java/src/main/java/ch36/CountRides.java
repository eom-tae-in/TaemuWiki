package ch36;

import static lab.Flow.*;
import static lab.Lab.*;

import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.KeyValueStore;

/** 같은 사건들을 세 가지로 세요. 줄의 수, 반납의 수, 지급할 점수의 수. */
public class CountRides {
    // #region lines
    /** 지역마다 온 줄의 수 */
    static void lines(KStream<String, String> returns) {
        returns.groupBy((ride, event) -> region(ride))
               .count(Materialized.as("lines"));
    }
    static String region(String ride) { return ride.split(":")[0]; }
    // #endregion

    // #region rides
    /** 대여마다 한 칸. 먼저 온 반납을 지키고, 취소가 오면 칸을 비워요. */
    static KTable<String, String> rides(KStream<String, String> returns) {
        return returns.groupByKey().aggregate(
                () -> null,                             // 처음에는 비어 있어요
                (ride, event, first) ->
                        event.endsWith("취소") ? null
                        : first != null ? first : event,
                Materialized.<String, String, KeyValueStore<Bytes, byte[]>>
                        as("rides").withValueSerde(Serdes.String()));
    }
    /** 반납한 대여의 수. 줄이 아니라 표의 칸을 세요. */
    static void returned(KTable<String, String> rides) {
        rides.groupBy((ride, first) -> KeyValue.pair(region(ride), first))
             .count(Materialized.as("returned"));
    }
    // #endregion

    public static void main(String[] args) {
        var b = new StreamsBuilder();
        KStream<String, String> returns = b.stream("returns");
        lines(returns); returned(rides(returns));
        try (var d = driver(b.build())) {
            var in = in(d, "returns");
            say("%s%s%s", wide("넣은 것", 20), wide("줄의 수", 16), "반납한 대여의 수");
            // #region input
            String[][] input = {{"A:R1", "E1 반납"}, {"A:R1", "E2 반납"},
                                {"B:R1", "E3 반납"}, {"A:R1", "E4 취소"},
                                {"A:R1", "E5 반납"}};
            // #endregion
            for (var r : input) {
                in.pipeInput(r[0], r[1]);
                say("%s%s%s", wide(r[0] + "  " + r[1], 20), wide(dump(d.<String, Long>getKeyValueStore("lines")), 16), dump(d.<String, Long>getKeyValueStore("returned")));
            }
            say("칸에 남은 것          %s", dump(d.<String, String>getKeyValueStore("rides")));
        }
    }
}
