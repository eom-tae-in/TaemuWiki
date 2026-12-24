package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.util.*;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;

/** 대여와 반납을 3시간 안에서 짝지어요. 짝이 없다는 답은 시간이 지나야 나와요. */
public class JoinInTime {
    public static void main(String[] args) {
        var b = new StreamsBuilder();
        // #region join
        KStream<String, String> rented = b.stream("rented");
        KStream<String, String> returned = b.stream("returned");
        rented.leftJoin(returned,
                (from, to) -> to == null ? from + "에서 빌리고 3시간 안에 반납 없음"
                                         : from + " → " + to,
                JoinWindows.ofTimeDifferenceAndGrace(
                                Duration.ofHours(3), Duration.ofMinutes(10))
                           .before(Duration.ZERO)) // 반납은 대여보다 앞설 수 없어요
              .to("trips");
        // #endregion
        try (var d = driver(b.build())) {
            var start = in(d, "rented"); var end = in(d, "returned"); var trips = out(d, "trips");
            say("%s%s", wide("넣은 것", 26), "나온 것");
            Object[][] steps = {{start, "R1", "10:00", "시청역"}, {start, "R2", "10:10", "광화문"}, {end, "R1", "10:40", "서울숲"}, {start, "R3", "10:20", "뚝섬역"},
                {end, "R3", "13:30", "잠실역"}, {start, "R4", "13:40", "시청역"}};
            for (var s : steps) {
                @SuppressWarnings("unchecked") var topic = (TestInputTopic<String, String>) s[0];
                topic.pipeInput("A:" + s[1], (String) s[3], OffsetDateTime.parse("2026-12-01T" + s[2] + ":00+09:00").toInstant());
                var came = new ArrayList<String>(); trips.readKeyValuesToList().forEach(r -> came.add(r.key + " " + r.value));
                say("%s%s", wide(s[2] + " " + s[1] + (s[0] == start ? " 대여" : " 반납") , 26), came.isEmpty() ? "-" : String.join(" / ", came));
            }
        }
    }
}
