package quality.ch32;

import java.util.function.LongUnaryOperator;

/** 맞는 요금 식 하나와, 1부에서 손으로 틀리게 바꾼 식 다섯 개예요. */
public enum Fees {
    // #region fees
    맞음(s -> s == 0 ? 0 : 200 * (1 + (s - 1) / 600)),
    M1(s -> s == 0 ? 0 : 200 * (1 + s / 600)),                       // 600초를 두 구간으로
    M2(s -> 200 * (s / 600)),                                        // 채운 구간만 셈
    M3(s -> s <= 1 ? 0 : 200 * (1 + (s - 1) / 600)),                 // 1초까지 무료
    M4(s -> s == 0 ? 200 : 200 * (1 + (s - 1) / 600)),               // 최소 200원
    M5(s -> s == 0 ? 0 : Math.min(600, 200 * (1 + (s - 1) / 600)));  // 최대 600원
    // #endregion

    private final LongUnaryOperator formula;
    Fees(LongUnaryOperator formula) { this.formula = formula; }
    public long price(long seconds) { return formula.applyAsLong(seconds); }
    public static Fees chosen() { return valueOf(System.getProperty("fee", "맞음")); }
}
