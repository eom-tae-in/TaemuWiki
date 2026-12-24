package ch37;

import static lab.Flow.*;
import static lab.Lab.*;

import java.time.*;
import java.util.*;
import org.apache.kafka.common.serialization.Serdes;
import org.apache.kafka.common.utils.Bytes;
import org.apache.kafka.streams.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.processor.api.*;
import org.apache.kafka.streams.processor.api.Record;
import org.apache.kafka.streams.state.WindowStore;

/** 자정에서 10분을 더 기다렸다가 하루를 마감해요. 마감을 부르는 것은 벽시계가 아니라 다음 레코드예요. */
public class Grace {
    // #region close
    static final Duration WAIT = Duration.ofMinutes(10);

    static void daily(KStream<String, String> returns) {
        returns.groupBy((ride, event) -> ride.split(":")[0])
               .windowedBy(new KoreanDay(WAIT))
               .count(Materialized.<String, Long, WindowStore<Bytes, byte[]>>
                       as("days").withKeySerde(Serdes.String())
                       .withRetention(Duration.ofDays(7)))    // 칸은 7일 보관
               .suppress(Suppressed.untilWindowCloses(       // 마감된 값만 한 번
                       Suppressed.BufferConfig.unbounded()))
               .toStream((day, n) ->
                       day.key() + "|" + date(day.window().startTime()))
               .mapValues(n -> n + "건")
               .to("closed");
    }
    // #endregion

    // #region late
    /** 이미 마감한 날의 반납은 버려지기 전에 따로 적어 둬요. */
    static class CatchLate
            extends ContextualProcessor<String, String, String, String> {
        long clock = Long.MIN_VALUE;                        // 여기까지 본 가장 늦은 시각
        @Override public void process(Record<String, String> r) {
            clock = Math.max(clock, r.timestamp());
            var day = date(Instant.ofEpochMilli(r.timestamp()));
            var closes = day.plusDays(1).atStartOfDay(KoreanDay.SEOUL).plus(WAIT);
            if (closes.toInstant().toEpochMilli() <= clock)
                context().forward(r.withKey(r.key().split(":")[0] + "|" + day));
        }
    }
    // #endregion
    static LocalDate date(Instant at) { return at.atZone(KoreanDay.SEOUL).toLocalDate(); }

    public static void main(String[] args) {
        var b = new StreamsBuilder(); KStream<String, String> returns = b.stream("returns");
        daily(returns); returns.process(CatchLate::new).to("late");
        try (var d = driver(b.build())) {
            var in = in(d, "returns"); var closed = out(d, "closed"); var late = out(d, "late");
            Map<String, Integer> report = new TreeMap<>(); String[] clock = {"-"};
            say("%s%s%s%s", wide("넣은 것", 32), wide("앱의 시계", 14), wide("12월 1일의 칸", 16), "나온 것");
            Object[][] steps = {
                {"R1, 1일 23:50 반납", "A:R1", "2026-12-01T23:50:00+09:00"}, {"R2, 2일 00:00:05 반납", "A:R2", "2026-12-02T00:00:05+09:00"},
                {"R3, 1일 23:59:58 반납", "A:R3", "2026-12-01T23:59:58+09:00"}, {"벽시계만 한 시간 뒤로", null, null},
                {"R4, 2일 00:10:01 반납", "A:R4", "2026-12-02T00:10:01+09:00"}, {"R5, 1일 23:58 반납", "A:R5", "2026-12-01T23:58:00+09:00"}};
            for (var s : steps) {
                if (s[1] == null) d.advanceWallClockTime(Duration.ofHours(1));
                else { var at = OffsetDateTime.parse((String) s[2]).toInstant(); in.pipeInput((String) s[1], "E" + ((String) s[1]).charAt(3), at); var t = at.atZone(KoreanDay.SEOUL).format(java.time.format.DateTimeFormatter.ofPattern("d일 HH:mm:ss")); if (clock[0].equals("-") || t.compareTo(clock[0]) > 0) clock[0] = t; }
                String first = "없음"; try (var it = d.<String, Long>getWindowStore("days").all()) { while (it.hasNext()) { var kv = it.next(); if (date(kv.key.window().startTime()).getDayOfMonth() == 1) first = kv.value + "건"; } }
                var came = new ArrayList<String>();
                for (var r : closed.readKeyValuesToList()) { came.add("마감 " + r.key + " " + r.value); report.put(r.key, Integer.parseInt(r.value.split("건")[0])); }
                for (var r : late.readKeyValuesToList()) { came.add("늦음 " + r.key + " " + r.value); report.merge(r.key, 1, Integer::sum); }
                say("%s%s%s%s", wide(s[0], 32), wide(clock[0], 14), wide(first, 16), String.join(", ", came));
            }
            say("%nStreams가 버린 레코드 %.0f건, 늦음 표를 더한 보고서 %s", dropped(d), report);
        }
    }
    static double dropped(TopologyTestDriver d) { return d.metrics().entrySet().stream().filter(e -> e.getKey().name().equals("dropped-records-total")).mapToDouble(e -> (double) e.getValue().metricValue()).sum(); }
}
