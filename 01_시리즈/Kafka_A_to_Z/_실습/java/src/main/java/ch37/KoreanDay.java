package ch37;

import java.time.*;
import java.util.*;
import org.apache.kafka.streams.kstream.*;
import org.apache.kafka.streams.kstream.internals.TimeWindow;

/** 서울의 자정부터 다음 자정까지를 한 창으로 봐요. */
// #region windows
public class KoreanDay extends Windows<TimeWindow> {
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    final Duration grace;
    KoreanDay(Duration grace) { this.grace = grace; }

    @Override public Map<Long, TimeWindow> windowsFor(long timestamp) {
        var day = Instant.ofEpochMilli(timestamp).atZone(SEOUL).toLocalDate();
        long from = day.atStartOfDay(SEOUL).toInstant().toEpochMilli();
        long to = day.plusDays(1).atStartOfDay(SEOUL).toInstant().toEpochMilli();
        return Map.of(from, new TimeWindow(from, to));
    }
    @Override public long size() { return Duration.ofDays(1).toMillis(); }
    @Override public long gracePeriodMs() { return grace.toMillis(); }
}
// #endregion
