package ch00;

import static kit.Kit.*;

import java.time.Instant;

/** 1,000점에서 시작한 지갑이 다섯 가지로 보일 수 있는 까닭. */
public class FiveBalances {
    //#region choices
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");      // 4월 1일 0시(한국)

    static int points(Instant at) { return at.isBefore(CUT) ? 200 : 300; }

    /** 어느 시각으로 금액을 고르고, 몇 번 지급했나. */
    static int balance(Instant basis, int times) { return 1000 + points(basis) * times; }
    //#endregion

    public static void main(String[] args) {
        Instant returned = CUT.minusMillis(1), processed = CUT.plusSeconds(60);
        int[] w = {8, 22, 11};
        row(w, "잔액", "금액을 고른 시각", "지급 횟수", "뜻");
        row(w, balance(returned, 0), "(아직 안 고름)", "0번", "아직이거나, 화면이 늦거나, 빠졌어요");
        row(w, balance(returned, 1), "반납을 확정한 시각", "1번", "약속대로예요");
        row(w, balance(processed, 1), "처리한 시각", "1번", "1분 늦은 처리가 금액을 바꿨어요");
        row(w, balance(returned, 2), "반납을 확정한 시각", "2번", "같은 사실을 두 번 지급했어요");
        row(w, balance(processed, 2), "처리한 시각", "2번", "둘 다 틀렸어요");
    }
}
