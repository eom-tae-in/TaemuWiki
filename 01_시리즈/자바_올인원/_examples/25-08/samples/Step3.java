// 3단계: 타입 코드를 enum으로(요금표가 한 곳에), 조건문을 데이터로
public class Step3 {
    enum Vehicle {
        CAR(30, 1000, 30000), TRUCK(10, 2000, 50000), EV(30, 500, 15000);
        final int freeMinutes; final long rate; final long dayMax;
        Vehicle(int f, long r, long m) { freeMinutes = f; rate = r; dayMax = m; }
        long parkingFee(int minutes, boolean weekend) {
            if (minutes <= freeMinutes) return 0;
            long fee = ((minutes - freeMinutes + 9) / 10) * rate;
            return Math.min(fee, weekend ? dayMax * 120 / 100 : dayMax);
        }
    }

    public static long fee(String type, int minutes, boolean weekend, boolean coupon, int memberLevel) {
        long fee = Vehicle.valueOf(type).parkingFee(minutes, weekend);
        if (memberLevel > 0) fee -= fee * (memberLevel * 10) / 100;
        if (coupon) fee = Math.max(fee - 2000, 0);
        return (fee + 99) / 100 * 100;
    }
}
