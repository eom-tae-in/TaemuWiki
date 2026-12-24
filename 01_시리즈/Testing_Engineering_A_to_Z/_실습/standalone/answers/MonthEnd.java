import java.time.*;
import java.util.*;

/** 연습문제 42. 31일에 가입한 손님은 2월에 돈을 안 냈어요. */
public class MonthEnd {
    interface Rule { boolean due(LocalDate joined, LocalDate today); }
    static final Rule OLD = (joined, today) -> today.getDayOfMonth() == joined.getDayOfMonth();
    static final Rule NEW = (joined, today) -> today.getDayOfMonth() == Math.min(joined.getDayOfMonth(), today.lengthOfMonth());

    /** 2026년 2월부터 12월까지 열한 번 받아야 해요. */
    static int charges(Rule rule, LocalDate joined) {
        return (int) LocalDate.of(2026, 2, 1).datesUntil(LocalDate.of(2027, 1, 1)).filter(d -> rule.due(joined, d)).count();
    }
    public static void main(String[] args) {
        System.out.println("가장 작은 재현: 1월 31일 가입, 2월 28일에 " + (OLD.due(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 2, 28)) ? "청구함" : "청구 안 함"));
        for (int day : new int[]{1, 28, 29, 30, 31}) {
            var joined = LocalDate.of(2026, 1, day);
            System.out.println("1월 " + day + "일 가입: 받을 횟수 11, 고치기 전 " + charges(OLD, joined) + ", 고친 뒤 " + charges(NEW, joined));
        }
        System.out.println("달마다 고친 뒤 정확히 한 번: " + everyMonthOnce());
    }
    static boolean everyMonthOnce() {
        for (int day = 1; day <= 31; day++) for (int m = 2; m <= 12; m++) {
            var month = YearMonth.of(2026, m); var joined = LocalDate.of(2026, 1, day);
            if (month.atDay(1).datesUntil(month.plusMonths(1).atDay(1)).filter(d -> NEW.due(joined, d)).count() != 1) return false;
        }
        return true;
    }
}
