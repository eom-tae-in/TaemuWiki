// 2단계: 조건문 분해 + 메서드 추출(중복된 세 갈래를 하나로)
public class Step2 {
    static final long WEEKEND_MAX_PERCENT = 120, COUPON_DISCOUNT = 2000;

    public static long fee(String type, int minutes, boolean weekend, boolean coupon, int memberLevel) {
        long fee = parkingFee(minutes, freeMinutes(type), ratePer10Minutes(type), dayMax(type, weekend));
        fee = applyMemberDiscount(fee, memberLevel);
        fee = applyCoupon(fee, coupon);
        return roundUpTo100(fee);
    }

    static long parkingFee(int minutes, int free, long rate, long max) {
        if (minutes <= free) return 0;
        long fee = ((minutes - free + 9) / 10) * rate;
        return Math.min(fee, max);
    }

    static int freeMinutes(String type) { return type.equals("TRUCK") ? 10 : type.equals("CAR") || type.equals("EV") ? 30 : Integer.MAX_VALUE; }
    static long ratePer10Minutes(String type) { return switch (type) { case "CAR" -> 1000; case "TRUCK" -> 2000; case "EV" -> 500; default -> 0; }; }
    static long dayMax(String type, boolean weekend) {
        long max = switch (type) { case "CAR" -> 30000; case "TRUCK" -> 50000; case "EV" -> 15000; default -> 0; };
        return weekend ? max * WEEKEND_MAX_PERCENT / 100 : max;
    }
    static long applyMemberDiscount(long fee, int level) { return level == 1 ? fee - fee * 10 / 100 : level == 2 ? fee - fee * 20 / 100 : fee; }
    static long applyCoupon(long fee, boolean coupon) { return coupon ? Math.max(fee - COUPON_DISCOUNT, 0) : fee; }
    static long roundUpTo100(long fee) { return (fee + 99) / 100 * 100; }
}
