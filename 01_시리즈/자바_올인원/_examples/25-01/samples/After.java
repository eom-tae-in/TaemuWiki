// 고친 뒤: 같은 규칙을 이름·작은 메서드·한 곳의 규칙으로 다시 쓴 코드예요.
public class After {

    static final long FREE_SHIPPING_THRESHOLD = 50_000;
    static final long SHIPPING_FEE = 3_000;
    static final long EXPRESS_FEE = 2_500;
    static final long GRADE_DISCOUNT_MINIMUM = 30_000;
    static final long FIRST_ORDER_DISCOUNT = 5_000;
    static final long COUPON_DISCOUNT = 3_000;
    static final long COUPON_MINIMUM = 20_000;

    enum Grade {
        VIP(10, true), GOLD(5, false), BASIC(0, false);

        final int discountPercent;
        final boolean freeShipping;

        Grade(int discountPercent, boolean freeShipping) {
            this.discountPercent = discountPercent;
            this.freeShipping = freeShipping;
        }

        static Grade from(String code) {
            if ("VIP".equals(code)) return VIP;
            if ("GOLD".equals(code)) return GOLD;
            return BASIC;
        }
    }

    enum Delivery { STANDARD, EXPRESS }

    record Order(Grade grade, long amount, boolean hasCoupon, boolean firstOrder, Delivery delivery) { }

    /** 할인까지 적용한 상품 금액(배송비 제외). 음수가 되지 않아요. */
    static long discountedAmount(Order o) {
        long price = o.amount() - gradeDiscount(o.grade(), o.amount());
        price -= promotionDiscount(o, price);
        return Math.max(price, 0);
    }

    static long gradeDiscount(Grade grade, long amount) {
        if (amount < GRADE_DISCOUNT_MINIMUM) return 0;
        return amount * grade.discountPercent / 100;
    }

    /** 첫 주문 할인과 쿠폰은 함께 쓰지 않고, 첫 주문 할인이 우선이에요. */
    static long promotionDiscount(Order o, long priceAfterGrade) {
        if (o.firstOrder()) return FIRST_ORDER_DISCOUNT;
        if (o.hasCoupon() && priceAfterGrade >= COUPON_MINIMUM) return COUPON_DISCOUNT;
        return 0;
    }

    static boolean isFreeShipping(Grade grade, long discounted) {
        return grade.freeShipping || discounted >= FREE_SHIPPING_THRESHOLD;
    }

    static long shippingFee(Order o, long discounted) {
        long fee = isFreeShipping(o.grade(), discounted) ? 0 : SHIPPING_FEE;
        return o.delivery() == Delivery.EXPRESS ? fee + EXPRESS_FEE : fee;
    }

    static long totalPrice(Order o) {
        long discounted = discountedAmount(o);
        return discounted + shippingFee(o, discounted);
    }

    static String shippingLabel(Order o) {
        return isFreeShipping(o.grade(), discountedAmount(o)) ? "무료 배송" : "배송비 3,000원";
    }

    // 실습에서 Before와 똑같이 부르기 위한 어댑터
    public static long calc(String g, long a, boolean c, boolean f, boolean e) {
        return totalPrice(new Order(Grade.from(g), a, c, f, e ? Delivery.EXPRESS : Delivery.STANDARD));
    }

    public static String label(String g, long a, boolean c, boolean f) {
        return shippingLabel(new Order(Grade.from(g), a, c, f, Delivery.STANDARD));
    }
}
