import java.time.*;
import java.time.temporal.*;

/** Duration(초 단위의 양) vs Period(달력 단위의 양) */
public class Amounts {
    public static void main(String[] args) {
        // ① Duration: 초 + 나노초
        Duration d = Duration.ofHours(2).plusMinutes(30);
        System.out.println("① " + d + " = " + d.toMinutes() + "분 = " + d.toSeconds() + "초, 부분: "
                + d.toHoursPart() + "시간 " + d.toMinutesPart() + "분, ofDays(1) = " + Duration.ofDays(1)
                + ", 음수 " + d.negated() + " → abs " + d.negated().abs());
        System.out.println("   parse(\"PT1H30M\") = " + Duration.parse("PT1H30M").toMinutes() + "분, 90분 ÷ 20분 = "
                + Duration.ofMinutes(90).dividedBy(Duration.ofMinutes(20)) + "번, × 3 = " + Duration.ofMinutes(90).multipliedBy(3));

        // ② Period: 연·월·일을 따로 센다
        Period p = Period.of(1, 14, 45);
        System.out.println("② " + p + " → normalized " + p.normalized() + " (일은 달로 바꾸지 않음), toTotalMonths = " + p.toTotalMonths()
                + ", parse(\"P2Y3M\") = " + Period.parse("P2Y3M").getMonths() + "개월 + " + Period.parse("P2Y3M").getYears() + "년");

        // ③ 두 시점 사이
        Instant a = Instant.parse("2026-10-23T07:30:00Z"), b = Instant.parse("2026-10-24T10:45:30Z");
        System.out.println("③ Duration.between(Instant) = " + Duration.between(a, b)
                + ", LocalTime 사이 = " + Duration.between(LocalTime.of(9, 0), LocalTime.of(18, 30)));
        LocalDate join = LocalDate.of(2024, 3, 15), today = LocalDate.of(2026, 10, 23);
        System.out.println("   Period.between(입사, 오늘) = " + Period.between(join, today) + " → "
                + Period.between(join, today).getYears() + "년 " + Period.between(join, today).getMonths() + "개월 "
                + Period.between(join, today).getDays() + "일");
        try { Duration.between(join, today); } catch (DateTimeException e) { System.out.println("   Duration.between(LocalDate…) → " + e.getMessage()); }

        // ④ ChronoUnit.between: 한 단위로 센 '완전한' 개수
        System.out.println("④ DAYS " + ChronoUnit.DAYS.between(join, today) + ", WEEKS " + ChronoUnit.WEEKS.between(join, today)
                + ", MONTHS " + ChronoUnit.MONTHS.between(join, today) + ", YEARS " + ChronoUnit.YEARS.between(join, today)
                + " | until: " + join.until(today, ChronoUnit.MONTHS) + ", 거꾸로 " + ChronoUnit.DAYS.between(today, join));
    }
}
