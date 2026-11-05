import java.time.*;
import java.time.temporal.*;

/** 만들기와 읽기 */
public class Basics {
    public static void main(String[] args) {
        // ① 만들기
        LocalDate d = LocalDate.of(2026, Month.OCTOBER, 23);
        LocalTime t = LocalTime.of(9, 15);
        LocalDateTime dt = LocalDateTime.of(2026, 10, 23, 9, 15, 30);
        System.out.println("① " + d + " | " + t + " | " + dt + " | " + LocalTime.of(9, 15, 0, 1_000) + " | " + LocalDate.parse("2026-02-28"));
        System.out.println("   조립: d.atTime(t) = " + d.atTime(t) + ", t.atDate(d) = " + t.atDate(d) + ", d.atStartOfDay() = " + d.atStartOfDay());
        System.out.println("   분해: dt.toLocalDate() = " + dt.toLocalDate() + ", dt.toLocalTime() = " + dt.toLocalTime());
        System.out.println("   상수: " + LocalTime.MIDNIGHT + " " + LocalTime.NOON + " " + LocalTime.MAX + " | " + LocalDate.MIN + " ~ " + LocalDate.MAX);
        System.out.println("   다른 방법: ofYearDay(2026, 296) = " + LocalDate.ofYearDay(2026, 296) + ", ofEpochDay(0) = " + LocalDate.ofEpochDay(0)
                + ", d.toEpochDay() = " + d.toEpochDay());

        // ② 읽기
        System.out.println("② " + d.getYear() + "년 " + d.getMonth() + "(" + d.getMonthValue() + ") " + d.getDayOfMonth() + "일 "
                + d.getDayOfWeek() + "(" + d.getDayOfWeek().getValue() + "), 올해 " + d.getDayOfYear() + "번째 날");
        System.out.println("   이달 " + d.lengthOfMonth() + "일, 올해 " + d.lengthOfYear() + "일, 윤년? " + d.isLeapYear()
                + " | 2028 윤년? " + LocalDate.of(2028, 1, 1).isLeapYear() + ", 2100 윤년? " + Year.isLeap(2100) + ", 2000 윤년? " + Year.isLeap(2000));
        System.out.println("   분기 " + d.get(IsoFields.QUARTER_OF_YEAR) + ", ISO 주차 " + d.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)
                + ", 일요일 값 = " + DayOfWeek.SUNDAY.getValue());

        // ③ 부분 타입
        YearMonth card = YearMonth.of(2028, 2);
        MonthDay birthday = MonthDay.of(2, 29);
        System.out.println("③ 카드 유효기간 " + card + " → 마지막 날 " + card.atEndOfMonth() + ", 그달 " + card.lengthOfMonth() + "일");
        System.out.println("   생일 " + birthday + ": 2026년에 있나? " + birthday.isValidYear(2026) + " → atYear(2026) = " + birthday.atYear(2026)
                + ", 2028년 = " + birthday.atYear(2028));
        System.out.println("   Year.of(2026).atDay(296) = " + Year.of(2026).atDay(296) + ", YearMonth.from(d) = " + YearMonth.from(d));
    }
}
