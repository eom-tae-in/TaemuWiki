import java.time.*;
import java.time.temporal.*;

/** 더하기·바꾸기·조정기 — 달의 끝을 조심 */
public class Calc {
    public static void main(String[] args) {
        LocalDate jan31 = LocalDate.of(2026, 1, 31);

        // ① 달 단위 계산은 '그달의 마지막 날'로 맞춘다
        System.out.println("① 1/31 + 1개월 = " + jan31.plusMonths(1) + ", 3/31 - 1개월 = " + LocalDate.of(2026, 3, 31).minusMonths(1)
                + ", 2028/2/29 + 1년 = " + LocalDate.of(2028, 2, 29).plusYears(1));

        // ② 그래서 결합법칙이 깨진다
        System.out.println("② 1/31 +1개월 +1개월 = " + jan31.plusMonths(1).plusMonths(1) + "  vs  1/31 +2개월 = " + jan31.plusMonths(2));
        System.out.println("   1/31 +1개월 -1개월 = " + jan31.plusMonths(1).minusMonths(1) + "  (원래대로 안 돌아옴)");

        // ③ 매달 31일 결제: 기준일에서 매번 n개월 더하기 vs 직전 결제일에서 1개월씩
        StringBuilder chained = new StringBuilder(), fromBase = new StringBuilder();
        LocalDate cur = jan31;
        for (int i = 0; i < 6; i++) {
            chained.append(cur.getMonthValue()).append('/').append(cur.getDayOfMonth()).append(' ');
            fromBase.append(jan31.plusMonths(i).getMonthValue()).append('/').append(jan31.plusMonths(i).getDayOfMonth()).append(' ');
            cur = cur.plusMonths(1);
        }
        System.out.println("③ 직전에서 +1개월씩: " + chained + "\n   기준일에서 +i개월:  " + fromBase);

        // ④ with: 특정 필드만 바꾼 복사본 (역시 달 끝에 맞춤)
        LocalDate d = LocalDate.of(2026, 10, 23);
        System.out.println("④ withDayOfMonth(1) = " + d.withDayOfMonth(1) + ", withMonth(2) of 3/31 = " + LocalDate.of(2026, 3, 31).withMonth(2)
                + ", withYear(2027) = " + d.withYear(2027) + ", with(DAY_OF_WEEK, 1) = " + d.with(ChronoField.DAY_OF_WEEK, 1));

        // ⑤ TemporalAdjusters: 자주 쓰는 날짜 규칙
        System.out.println("⑤ 이달 첫날 " + d.with(TemporalAdjusters.firstDayOfMonth()) + ", 말일 " + d.with(TemporalAdjusters.lastDayOfMonth())
                + ", 다음 달 첫날 " + d.with(TemporalAdjusters.firstDayOfNextMonth()));
        System.out.println("   다음 금요일 " + d.with(TemporalAdjusters.next(DayOfWeek.FRIDAY)) + ", 오늘 포함 다음 금요일 " + d.with(TemporalAdjusters.nextOrSame(DayOfWeek.FRIDAY))
                + ", 이달 마지막 금요일 " + d.with(TemporalAdjusters.lastInMonth(DayOfWeek.FRIDAY)) + ", 이달 둘째 화요일 " + d.with(TemporalAdjusters.dayOfWeekInMonth(2, DayOfWeek.TUESDAY)));

        // ⑥ LocalTime은 자정을 넘으면 돌아온다
        LocalTime late = LocalTime.of(23, 30);
        System.out.println("⑥ 23:30 + 2시간 = " + late.plusHours(2) + ", LocalDateTime으로는 " + LocalDate.of(2026, 10, 23).atTime(late).plusHours(2));
    }
}
