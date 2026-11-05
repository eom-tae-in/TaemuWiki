// 02-11 실습 — 같은 동작, 좋은 이름과 컨벤션
public class After {
    private static final int MEMBER_DISCOUNT_PERCENT = 10;

    static int totalPrice(int[] itemPrices, boolean isMember) {
        int total = 0;
        for (int price : itemPrices) {
            if (price > 0) {               // 환불(음수) 항목은 빼요
                total += price;
            }
        }
        if (isMember) {
            total = total * (100 - MEMBER_DISCOUNT_PERCENT) / 100;
        }
        return total;
    }

    public static void main(String[] args) {
        System.out.println(totalPrice(new int[] {12000, -500, 8000}, true));
    }
}
