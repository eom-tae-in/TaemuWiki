import java.time.*;
import java.time.temporal.*;

/** 잘림, 달의 끝, 서머타임 — between과 plus의 함정 */
public class Traps {
    public static void main(String[] args) {
        // ① 잘림: 완전한 단위만 센다
        LocalDateTime night = LocalDateTime.of(2026, 10, 23, 23, 0), morning = LocalDateTime.of(2026, 10, 24, 1, 0);
        System.out.println("① 23:00 → 다음 날 01:00: DAYS.between(날짜시각) = " + ChronoUnit.DAYS.between(night, morning)
                + ", DAYS.between(날짜) = " + ChronoUnit.DAYS.between(night.toLocalDate(), morning.toLocalDate())
                + ", HOURS = " + ChronoUnit.HOURS.between(night, morning));

        // ② 달의 끝: 1/31 → 2/28 은 '한 달'이 안 된다
        LocalDate jan31 = LocalDate.of(2026, 1, 31), feb28 = LocalDate.of(2026, 2, 28), mar1 = LocalDate.of(2026, 3, 1);
        System.out.println("② 1/31→2/28: MONTHS " + ChronoUnit.MONTHS.between(jan31, feb28) + ", Period " + Period.between(jan31, feb28)
                + " | 1/31→3/1: MONTHS " + ChronoUnit.MONTHS.between(jan31, mar1) + ", Period " + Period.between(jan31, mar1)
                + " | 그런데 1/31.plusMonths(1) = " + jan31.plusMonths(1));

        // ③ 나이: 생일이 지났는가
        LocalDate birth = LocalDate.of(2000, 2, 29);
        for (LocalDate on : new LocalDate[]{LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 1), LocalDate.of(2028, 2, 29)}) {
            System.out.println("③ 2000-02-29생, " + on + " 기준 만 나이 = " + Period.between(birth, on).getYears());
        }

        // ④ 서머타임: Duration의 하루 vs Period의 하루
        ZonedDateTime sat = ZonedDateTime.of(2026, 3, 7, 12, 0, 0, 0, ZoneId.of("America/New_York"));
        System.out.println("④ +Period.ofDays(1)   = " + sat.plus(Period.ofDays(1)).toLocalTime()
                + ", +Duration.ofDays(1) = " + sat.plus(Duration.ofDays(1)).toLocalTime()
                + " | 그 사이 HOURS.between = " + ChronoUnit.HOURS.between(sat, sat.plus(Period.ofDays(1)))
                + ", DAYS.between = " + ChronoUnit.DAYS.between(sat, sat.plus(Period.ofDays(1))));

        // ⑤ 단위가 맞지 않으면
        try { LocalDate.of(2026, 10, 23).plus(Duration.ofHours(1)); } catch (DateTimeException e) { System.out.println("⑤ LocalDate + 1시간 → " + e.getMessage()); }
        try { Instant.EPOCH.plus(Period.ofYears(1)); } catch (DateTimeException e) { System.out.println("   Instant + 1년 → " + e.getMessage()); }
        System.out.println("   LocalDate + Duration.ofDays(2)? → " + tryIt(() -> LocalDate.of(2026, 10, 23).plus(Duration.ofDays(2))));

        // ⑥ 자르기
        Instant t = Instant.parse("2026-10-23T07:31:42.987654321Z");
        System.out.println("⑥ truncatedTo: 초 " + t.truncatedTo(ChronoUnit.SECONDS) + ", 시 " + t.truncatedTo(ChronoUnit.HOURS)
                + ", 일 " + t.truncatedTo(ChronoUnit.DAYS) + " | LocalTime 분 " + LocalTime.of(9, 47, 13).truncatedTo(ChronoUnit.MINUTES));
    }

    static String tryIt(java.util.function.Supplier<Object> s) {
        try { return String.valueOf(s.get()); } catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
    }
}
