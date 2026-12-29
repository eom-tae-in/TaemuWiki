package pebble.stats;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** 한국 달력의 날짜를 시각의 구간으로 바꿔요. from은 들어가고 until은 빠져요(11장). */
public record Period(Instant from, Instant until) {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    public static Period of(LocalDate firstDay, int days) {
        return new Period(firstDay.atStartOfDay(SEOUL).toInstant(),
                firstDay.plusDays(days).atStartOfDay(SEOUL).toInstant());
    }
}
