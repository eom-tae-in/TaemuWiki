package shop;

public class Discount {
    /** 수량 10개 이상이면 10% 할인, 회원이고 합계가 5만 원을 넘으면 5,000원 더 할인 */
    public static long apply(long price, int qty, boolean member) {
        long total = price * qty;
        if (qty >= 10) {
            total = total * 90 / 100;
        }
        if (member && total > 50_000) {
            total -= 5_000;
        }
        return total;
    }
}
