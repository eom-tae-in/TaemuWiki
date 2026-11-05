package com.example;

/**
 * 장바구니 금액을 계산해요.
 *
 * <p>모든 금액은 <b>원 단위 정수(long)</b>로 다뤄요. 실수 오차를 피하려고요
 * (자세한 이유는 {@link Math#addExact(long, long)}의 설명을 참고하세요).
 *
 * @since 1.0
 */
public class PriceCalculator {

    /** 회원 할인율(퍼센트). */
    public static final int MEMBER_DISCOUNT_PERCENT = 10;

    /**
     * 상품 가격들의 합계를 구해요. 회원이면 할인을 적용해요.
     *
     * <p>사용 예:
     * {@snippet :
     * long total = PriceCalculator.total(new long[] {12000, 8000}, true);  // @highlight substring="true"
     * // total == 18000
     * }
     *
     * @param prices   상품 가격들(원). {@code null}이면 안 돼요
     * @param isMember 회원이면 {@code true}
     * @return 할인까지 적용한 합계(원)
     * @throws ArithmeticException 합계가 {@code long} 범위를 넘으면
     * @see #MEMBER_DISCOUNT_PERCENT
     */
    public static long total(long[] prices, boolean isMember) {
        long sum = 0;
        for (long p : prices) {
            sum = Math.addExact(sum, p);            // 넘치면 예외 (03-07)
        }
        // 왜 나누기를 마지막에? → 곱하고 나누면 반올림 오차가 한 번만 생겨요
        return isMember ? sum * (100 - MEMBER_DISCOUNT_PERCENT) / 100 : sum;
    }

    /// 배송비를 구해요. **3만 원 이상**이면 무료예요.
    ///
    /// 마크다운 문서 주석(JDK 23+)이라 `///`로 시작해요.
    /// 링크도 대괄호로: [#total(long[], boolean)]
    ///
    /// @param total 상품 합계(원)
    /// @return 배송비(원)
    public static long shippingFee(long total) {
        return total >= 30_000 ? 0 : 3_000;
    }

    /**
     * 옛 방식의 합계 계산.
     *
     * @deprecated 넘침을 검사하지 않아요. {@link #total(long[], boolean)}을 쓰세요.
     */
    @Deprecated(since = "1.1", forRemoval = true)
    public static int legacyTotal(int[] prices) {
        int sum = 0;
        for (int p : prices) sum += p;
        return sum;
    }

    public static long noDoc(long x) { return x; }   // 문서 주석이 없는 공개 메서드
}
