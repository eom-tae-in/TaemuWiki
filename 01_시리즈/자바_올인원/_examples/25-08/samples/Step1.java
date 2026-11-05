// 1단계: 이름 바꾸기 + 숫자에 이름 붙이기(동작은 그대로)
public class Step1 {
    static final int CAR_FREE_MINUTES = 30, TRUCK_FREE_MINUTES = 10, EV_FREE_MINUTES = 30;
    static final long CAR_RATE = 1000, TRUCK_RATE = 2000, EV_RATE = 500;       // 10분당
    static final long CAR_DAY_MAX = 30000, TRUCK_DAY_MAX = 50000, EV_DAY_MAX = 15000;
    static final long WEEKEND_MAX_PERCENT = 120, COUPON_DISCOUNT = 2000;

    public static long fee(String type, int minutes, boolean weekend, boolean coupon, int memberLevel) {
        long fee = 0;
        if (type.equals("CAR")) {
            if (minutes > CAR_FREE_MINUTES) {
                fee = ((minutes - CAR_FREE_MINUTES + 9) / 10) * CAR_RATE;
                long max = weekend ? CAR_DAY_MAX * WEEKEND_MAX_PERCENT / 100 : CAR_DAY_MAX;
                if (fee > max) fee = max;
            }
        } else if (type.equals("TRUCK")) {
            if (minutes > TRUCK_FREE_MINUTES) {
                fee = ((minutes - TRUCK_FREE_MINUTES + 9) / 10) * TRUCK_RATE;
                long max = weekend ? TRUCK_DAY_MAX * WEEKEND_MAX_PERCENT / 100 : TRUCK_DAY_MAX;
                if (fee > max) fee = max;
            }
        } else if (type.equals("EV")) {
            if (minutes > EV_FREE_MINUTES) {
                fee = ((minutes - EV_FREE_MINUTES + 9) / 10) * EV_RATE;
                long max = weekend ? EV_DAY_MAX * WEEKEND_MAX_PERCENT / 100 : EV_DAY_MAX;
                if (fee > max) fee = max;
            }
        }
        if (memberLevel == 1) fee = fee - fee * 10 / 100;
        if (memberLevel == 2) fee = fee - fee * 20 / 100;
        if (coupon) {
            fee = fee - COUPON_DISCOUNT;
            if (fee < 0) fee = 0;
        }
        fee = (fee + 99) / 100 * 100;
        return fee;
    }
}
