import java.time.*;
import java.time.temporal.*;

/** java.time의 확장 지점: 직접 만든 조정기(TemporalAdjuster)와 질의(TemporalQuery) */
public class Extend {
    // 다음 영업일(토·일 건너뛰기) — 람다 하나로 만든다
    static final TemporalAdjuster NEXT_BUSINESS_DAY = t -> {
        LocalDate d = LocalDate.from(t).plusDays(1);
        while (d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return t.with(d);                         // 원래 타입(LocalDateTime 등)을 유지
    };
    static final TemporalQuery<Boolean> IS_WEEKEND = t -> {
        DayOfWeek w = DayOfWeek.from(t);
        return w == DayOfWeek.SATURDAY || w == DayOfWeek.SUNDAY;
    };

    public static void main(String[] args) {
        LocalDate fri = LocalDate.of(2026, 10, 23);
        System.out.println("① 금요일 " + fri + " 다음 영업일 = " + fri.with(NEXT_BUSINESS_DAY));
        System.out.println("   LocalDateTime에도 그대로: " + fri.atTime(18, 0).with(NEXT_BUSINESS_DAY));
        System.out.println("② 내장 조정기: 이달 말일 " + fri.with(TemporalAdjusters.lastDayOfMonth())
                + ", 다음 월요일 " + fri.with(TemporalAdjusters.next(DayOfWeek.MONDAY)));
        System.out.println("③ 질의: " + fri + " 주말? " + fri.query(IS_WEEKEND)
                + ", " + fri.plusDays(1) + " 주말? " + fri.plusDays(1).query(IS_WEEKEND)
                + ", ZonedDateTime도 질의 가능: " + fri.atStartOfDay(ZoneId.of("Asia/Seoul")).query(IS_WEEKEND));
        System.out.println("④ 내장 질의: 정밀도 " + LocalTime.of(9, 15).query(TemporalQueries.precision())
                + " / " + fri.query(TemporalQueries.precision()) + ", 시간대 " + fri.atStartOfDay(ZoneId.of("Asia/Seoul")).query(TemporalQueries.zone())
                + ", LocalDate의 시간대 " + fri.query(TemporalQueries.zone()));
    }
}
