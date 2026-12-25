package ch05;

import static kit.Kit.*;

import java.time.Instant;
import java.util.List;

/** 자주 바뀌는 것이 "단가와 시작일"이라면 그 둘만 열어 둬요. */
public class Periods {
    //#region periods
    record Period(String version, Instant from, int points) { }

    static final List<Period> PERIODS = List.of(                      // 시작이 늦은 것부터
            new Period("v2", Instant.parse("2026-03-31T15:00:00Z"), 300),
            new Period("v1", Instant.EPOCH, 200));

    static Period at(List<Period> periods, Instant returnedAt) {
        return periods.stream()
                .filter(p -> !returnedAt.isBefore(p.from()))
                .findFirst().orElseThrow();
    }
    //#endregion

    public static void main(String[] args) {
        var next = new java.util.ArrayList<>(PERIODS);
        next.addFirst(new Period("v3(가상)", Instant.parse("2026-06-30T15:00:00Z"), 350));
        for (var day : new String[]{"2026-03-31T14:59:59.999Z", "2026-03-31T15:00:00Z", "2026-07-01T00:00:00Z"}) {
            var t = Instant.parse(day);
            say("%-25s 지금 %s %d점, 한 줄 더한 뒤 %s %d점", day, at(PERIODS, t).version(), at(PERIODS, t).points(), at(next, t).version(), at(next, t).points());
        }
    }
}
