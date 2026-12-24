package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.processor.TimestampExtractor;

/** 시계가 2099년인 단말기 하나가 그 뒤의 모든 반납을 "늦은 것"으로 만들어요. */
public class BadClock {
    // #region guard
    /** 도착한 시각보다 5분 넘게 앞선 반납 시각은 믿지 않아요. */
    public static class NotFromFuture implements TimestampExtractor {
        @Override
        public long extract(ConsumerRecord<Object, Object> r, long partitionTime) {
            long returned = WhichDay.returnedAt((String) r.value()).toEpochMilli();
            long limit = r.timestamp() + Duration.ofMinutes(5).toMillis();
            // 너무 앞섰으면 도착한 시각으로 대신해요
            return returned > limit ? r.timestamp() : returned;
        }
    }
    // #endregion

    public static void main(String[] args) {
        run("값에 적힌 시각을 그대로 믿음", new WhichDay.ReturnedAt());
        run("5분 넘게 앞선 시각은 안 믿음", new NotFromFuture());
    }
    static void run(String what, TimestampExtractor how) {
        var b = new StreamsBuilder();
        b.stream("returns", Consumed.<String, String>with(how)).groupBy((ride, e) -> ride.split(":")[0])
         .windowedBy(new KoreanDay(Grace.WAIT)).count(Materialized.as("days"));
        try (var d = driver(b.build())) {
            var in = in(d, "returns"); say("[%s]", what); var at = OffsetDateTime.parse("2026-12-01T10:00:00+09:00");
            for (int i = 1; i <= 10; i++) {
                var t = at.plusMinutes(i);
                in.pipeInput("A:R" + i, "E" + i + " " + (i == 4 ? "2099-01-01T00:00:00+09:00" : t), t.plusSeconds(1).toInstant());
            }
            try (var it = d.<String, Long>getWindowStore("days").all()) { it.forEachRemaining(kv -> say("  %s  %d건", kv.key.window().startTime().atZone(KoreanDay.SEOUL).toLocalDate(), kv.value)); }
            say("  버린 레코드 %.0f건", Grace.dropped(d));
        }
    }
}
