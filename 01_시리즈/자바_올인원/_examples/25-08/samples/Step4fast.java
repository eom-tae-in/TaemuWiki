// 4단계(측정 뒤 고침): 매개변수 객체 + 이름 있는 개념(요금 = 주차비 → 회원 할인 → 쿠폰 → 100원 올림)
import java.time.Duration;

public class Step4fast {
    enum Vehicle {
        CAR(30, 1000, 30000), TRUCK(10, 2000, 50000), EV(30, 500, 15000);
        final int freeMinutes; final long ratePer10Min; final long dayMax;
        Vehicle(int f, long r, long m) { freeMinutes = f; ratePer10Min = r; dayMax = m; }
    }

    enum Membership {
        NONE(0), SILVER(10), GOLD(20);
        final int discountPercent;
        Membership(int p) { discountPercent = p; }
    }

    record Ticket(Vehicle vehicle, Duration parked, boolean weekend, boolean coupon, Membership membership) { }

    static final Membership[] MEMBERSHIPS = Membership.values();   // values()는 부를 때마다 배열을 복사해요
    static final long COUPON_DISCOUNT = 2000;
    static final int WEEKEND_MAX_PERCENT = 120;

    static long fee(Ticket t) {
        long fee = parkingFee(t);
        fee -= fee * t.membership().discountPercent / 100;
        if (t.coupon()) fee = Math.max(fee - COUPON_DISCOUNT, 0);
        return roundUpTo100(fee);
    }

    static long parkingFee(Ticket t) {
        Vehicle v = t.vehicle();
        long chargeable = t.parked().toMinutes() - v.freeMinutes;
        if (chargeable <= 0) return 0;
        long fee = ceilDiv(chargeable, 10) * v.ratePer10Min;
        long max = t.weekend() ? v.dayMax * WEEKEND_MAX_PERCENT / 100 : v.dayMax;
        return Math.min(fee, max);
    }

    static long ceilDiv(long a, long b) { return Math.ceilDiv(a, b); }
    static long roundUpTo100(long fee) { return ceilDiv(fee, 100) * 100; }

    // 실습에서 옛 코드와 똑같이 부르기 위한 어댑터
    public static long fee(String type, int minutes, boolean weekend, boolean coupon, int memberLevel) {
        return fee(new Ticket(Vehicle.valueOf(type), Duration.ofMinutes(minutes), weekend, coupon, MEMBERSHIPS[memberLevel]));
    }
}
