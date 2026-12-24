package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.util.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.state.Stores;

/** 12월 2일에 점수가 200에서 300으로 올랐어요. 1일에 반납하고 늦게 도착한 것은 몇 점일까요? */
public class PointsThen {
    // #region tables
    /** 마지막에 온 값만 가져요. */
    static KTable<String, String> latest(StreamsBuilder b) {
        return b.table("rules", Materialized.as("rules"));
    }
    /** 지난 값도 7일 동안 시각과 함께 가져요. */
    static KTable<String, String> versioned(StreamsBuilder b) {
        var sevenDays = Stores.persistentVersionedKeyValueStore(
                "rules", Duration.ofDays(7));
        return b.table("rules", Materialized.<String, String>as(sevenDays)
                .withKeySerde(Serdes.String()).withValueSerde(Serdes.String()));
    }
    // #endregion
    public static void main(String[] args) {
        say("%s%s%s", wide("반납한 때 / 도착한 차례", 34), wide("마지막 값만", 14), "지난 값도");
        var rows = new ArrayList<List<String>>();
        for (boolean keep : new boolean[] {false, true}) {
            var b = new StreamsBuilder(); var rules = keep ? versioned(b) : latest(b);
            // #region lookup
            b.<String, String>stream("returns")
             .join(rules, (event, points) -> points)       // 반납의 시각에 유효한 점수
             .to("granted");
            // #endregion
            try (var d = driver(b.build())) {
                var rule = in(d, "rules"); var ret = in(d, "returns"); var out = out(d, "granted"); var got = new ArrayList<String>();
                rule.pipeInput("RETURN", "200", at("01", "00:00")); ret.pipeInput("RETURN", "E1", at("01", "10:00")); got.add(out.readValue());
                rule.pipeInput("RETURN", "300", at("02", "00:00")); ret.pipeInput("RETURN", "E2", at("02", "09:00")); got.add(out.readValue());
                ret.pipeInput("RETURN", "E3", at("01", "23:59")); got.add(out.readValue());
                rule.pipeInput("RETURN", "250", at("01", "12:00")); ret.pipeInput("RETURN", "E4", at("02", "10:00")); got.add(out.readValue());
                rows.add(got);
            }
        }
        String[] what = {"1일 10:00", "2일 09:00 (규칙이 300이 된 뒤)", "1일 23:59 (늦게 도착)", "2일 10:00 (옛 규칙이 늦게 온 뒤)"};
        for (int i = 0; i < what.length; i++) say("%s%s%s", wide(what[i], 34), wide(rows.get(0).get(i), 14), rows.get(1).get(i));
    }
    static Instant at(String day, String time) { return OffsetDateTime.parse("2026-12-" + day + "T" + time + ":00+09:00").toInstant(); }
}
