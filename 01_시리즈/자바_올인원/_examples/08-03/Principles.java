import java.time.*;
import java.time.chrono.*;
import java.time.format.*;
import java.time.temporal.*;

/** java.time 설계 원칙을 코드로 확인 */
public class Principles {
    public static void main(String[] args) {
        // ① 불변: 바꾸는 메서드는 새 객체를 돌려준다
        LocalDate d = LocalDate.of(2026, 10, 23);
        d.plusDays(1);                                       // ❌ 결과를 버림
        LocalDate next = d.plusDays(1);                      // ✅ 새 객체를 받기
        System.out.println("① d.plusDays(1) 후 d = " + d + ", next = " + next + ", 같은 객체? " + (d == next));

        // ② 개념마다 타입 하나: 없는 정보는 물어볼 수도 없다
        System.out.println("② LocalDate에 시(HOUR) 있나? " + d.isSupported(ChronoField.HOUR_OF_DAY)
                + ", LocalTime에 일(DAY) 있나? " + LocalTime.NOON.isSupported(ChronoField.DAY_OF_MONTH)
                + ", Instant에 연(YEAR) 있나? " + Instant.EPOCH.isSupported(ChronoField.YEAR));
        try {
            Instant.from(LocalDateTime.of(2026, 10, 23, 16, 30));
        } catch (DateTimeException e) {
            System.out.println("   Instant.from(LocalDateTime) → " + e.getMessage().replaceAll(" of type .*", "…"));
        }

        // ③ 잘못된 값은 즉시, 분명하게 실패
        try { LocalDate.of(2026, 2, 30); } catch (DateTimeException e) { System.out.println("③ LocalDate.of(2026, 2, 30) → " + e.getMessage()); }
        try { LocalDate.of(2026, 13, 1); } catch (DateTimeException e) { System.out.println("   LocalDate.of(2026, 13, 1) → " + e.getMessage()); }
        System.out.println("   달은 1부터: Month.OCTOBER.getValue() = " + Month.OCTOBER.getValue() + ", 요일: " + d.getDayOfWeek() + " (" + d.getDayOfWeek().getValue() + ")");

        // ④ null은 받지 않는다
        try { d.plusDays(1).isBefore(null); } catch (NullPointerException e) { System.out.println("④ isBefore(null) → NPE: " + e.getMessage()); }

        // ⑤ 이름 규칙: of·parse·from·with·plus·minus·at·to·get·is
        LocalDateTime ldt = d.atTime(16, 30);                               // at: 정보를 더해 다른 타입으로
        ZonedDateTime zdt = ldt.atZone(ZoneId.of("Asia/Seoul"));
        System.out.println("⑤ of→" + d + ", at→" + ldt + ", atZone→" + zdt
                + ", with→" + d.withDayOfMonth(1) + ", to→" + zdt.toLocalDate()
                + ", parse→" + LocalTime.parse("09:15") + ", from→" + LocalDate.from(zdt));

        // ⑥ 기본은 ISO-8601: toString과 parse가 왕복한다
        String iso = zdt.toString();
        System.out.println("⑥ toString = " + iso + " → parse 왕복 equals: " + ZonedDateTime.parse(iso).equals(zdt)
                + ", Duration = " + Duration.ofMinutes(90) + ", Period = " + Period.of(1, 2, 3));

        // ⑦ 다른 달력은 '명시적으로'만
        System.out.println("⑦ 기본 연도 " + d.getYear() + " | 불기 " + ThaiBuddhistDate.from(d)
                + " | 일본 " + JapaneseDate.from(d) + " | 민국 " + MinguoDate.from(d)
                + " | 기본 달력 " + d.getChronology());

        // ⑧ 값 기반 클래스: == 가 아니라 equals
        LocalDate a = LocalDate.of(2026, 10, 23), b = LocalDate.parse("2026-10-23");
        System.out.println("⑧ a == b ? " + (a == b) + ", a.equals(b) ? " + a.equals(b) + ", compareTo = " + a.compareTo(b));
    }
}
