package quality.answers;

/** 연습문제 33. 도서관 연체료. "20일이 넘어도 2,000원까지만"이라는 약속이 빠져 있어요. */
public final class LateFee {
    private LateFee() {}
    // #region late
    public static long price(int days) {
        if (days <= 0) return 0;
        return days * 100L;
    }
    // #endregion
}
