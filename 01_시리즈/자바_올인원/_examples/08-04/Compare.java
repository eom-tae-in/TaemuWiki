import java.time.*;
import java.util.*;
import java.util.stream.*;

/** 비교·정렬·구간 */
public class Compare {
    public static void main(String[] args) {
        LocalDate a = LocalDate.of(2026, 10, 23), b = LocalDate.of(2026, 12, 25);
        System.out.println("① a.isBefore(b) " + a.isBefore(b) + ", a.isAfter(b) " + a.isAfter(b) + ", a.compareTo(b) " + a.compareTo(b)
                + ", a.isEqual(a) " + a.isEqual(LocalDate.of(2026, 10, 23)));

        List<LocalDate> list = new ArrayList<>(List.of(b, LocalDate.of(2026, 1, 1), a));
        Collections.sort(list);
        System.out.println("② 정렬 " + list + ", 최대 " + Collections.max(list));

        // ③ 구간 순회 (9+): 2026년 10월의 평일 수
        LocalDate first = LocalDate.of(2026, 10, 1);
        long weekdays = first.datesUntil(first.plusMonths(1))
                .filter(x -> x.getDayOfWeek().getValue() <= 5).count();
        System.out.println("③ 2026-10 평일 수 = " + weekdays + ", 금요일들 = "
                + first.datesUntil(first.plusMonths(1)).filter(x -> x.getDayOfWeek() == DayOfWeek.FRIDAY).map(LocalDate::getDayOfMonth).toList());

        // ④ "기간 안에 있나" — 끝을 포함할지 정하기 (반열린 구간)
        LocalDate start = LocalDate.of(2026, 10, 1), endExclusive = LocalDate.of(2026, 11, 1);
        for (LocalDate x : new LocalDate[]{LocalDate.of(2026, 10, 31), LocalDate.of(2026, 11, 1)}) {
            boolean in = !x.isBefore(start) && x.isBefore(endExclusive);
            System.out.println("④ " + x + " 은 10월 [10/1, 11/1) 안? " + in);
        }

        // ⑤ 자정을 넘는 시간 구간은 LocalTime 비교로 틀린다
        LocalTime nightStart = LocalTime.of(22, 0), nightEnd = LocalTime.of(6, 0), now = LocalTime.of(1, 30);
        boolean naive = now.isAfter(nightStart) && now.isBefore(nightEnd);
        boolean right = nightStart.isBefore(nightEnd)
                ? !now.isBefore(nightStart) && now.isBefore(nightEnd)
                : !now.isBefore(nightStart) || now.isBefore(nightEnd);    // 자정을 넘는 구간
        System.out.println("⑤ 01:30은 야간(22:00~06:00)? 단순 비교 " + naive + ", 자정 넘김 처리 " + right);
    }
}
