import java.time.*;
import java.time.temporal.*;
import java.util.*;
import java.util.stream.*;

/** "일별 매출" — 하루를 어느 시간대로 자르나 */
public class DailyStats {
    public static void main(String[] args) {
        List<Instant> orders = List.of(
                Instant.parse("2026-10-22T14:30:00Z"),   // 서울 10/22 23:30
                Instant.parse("2026-10-22T15:10:00Z"),   // 서울 10/23 00:10
                Instant.parse("2026-10-22T23:50:00Z"),   // 서울 10/23 08:50
                Instant.parse("2026-10-23T01:00:00Z"),   // 서울 10/23 10:00
                Instant.parse("2026-10-23T14:59:00Z"));  // 서울 10/23 23:59
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        Map<LocalDate, Long> byUtc = orders.stream().collect(Collectors.groupingBy(
                i -> LocalDate.ofInstant(i.truncatedTo(ChronoUnit.DAYS), ZoneOffset.UTC), TreeMap::new, Collectors.counting()));
        Map<LocalDate, Long> bySeoul = orders.stream().collect(Collectors.groupingBy(
                i -> LocalDate.ofInstant(i, seoul), TreeMap::new, Collectors.counting()));
        System.out.println("① UTC 날짜로 묶기(truncatedTo DAYS)  " + byUtc);
        System.out.println("② 서울 날짜로 묶기(ofInstant(서울))   " + bySeoul);

        // ③ "서울의 10월 23일"을 DB 조회 조건(순간의 반열린 구간)으로
        LocalDate day = LocalDate.of(2026, 10, 23);
        Instant from = day.atStartOfDay(seoul).toInstant(), to = day.plusDays(1).atStartOfDay(seoul).toInstant();
        long count = orders.stream().filter(i -> !i.isBefore(from) && i.isBefore(to)).count();
        System.out.println("③ 서울 10/23 = [" + from + ", " + to + ") → " + count + "건");
    }
}
