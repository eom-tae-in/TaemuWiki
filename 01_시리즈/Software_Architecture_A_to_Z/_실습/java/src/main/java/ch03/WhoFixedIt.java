package ch03;

import static kit.Kit.*;

import java.time.Instant;

/** 구조를 바꾼 효과와 시각 버그를 고친 효과를 따로 재요. 자정 1밀리초 전에 반납하고 1분 뒤에 처리한 한 건이에요. */
public class WhoFixedIt {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    static int points(Instant at) { return at.isBefore(CUT) ? 200 : 300; }

    public static void main(String[] args) {
        Instant returned = CUT.minusMillis(1), processed = CUT.plusSeconds(60);
        int[] w = {26, 22, 18};
        row(w, "구조", "금액을 고른 시각", "지급", "판정");
        for (var s : new String[]{"직접 계산", "후속 처리로 분리"}) for (var basis : new String[]{"처리한 시각", "반납을 확정한 시각"}) {
            int p = points(basis.startsWith("처리") ? processed : returned);
            row(w, s, basis, p + "점", p == 200 ? "맞음" : "틀림");
        }
    }
}
