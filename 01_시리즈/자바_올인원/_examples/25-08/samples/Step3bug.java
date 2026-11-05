// 3단계(실수 섞임): 타입 코드를 enum으로 바꾸면서 올림 계산을 "더 읽기 쉽게" 바꾼 버전
public class Step3bug {
    enum Vehicle {
        CAR(30, 1000, 30000), TRUCK(10, 2000, 50000), EV(30, 500, 15000);
        final int freeMinutes; final long rate; final long dayMax;
        Vehicle(int f, long r, long m) { freeMinutes = f; rate = r; dayMax = m; }
        long parkingFee(int minutes, boolean weekend) {
            if (minutes <= freeMinutes) return 0;
            long fee = ((minutes - freeMinutes) / 10 + 1) * rate;    // "10분 단위 올림"을 몫 + 1로(같은 줄 알았어요)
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
