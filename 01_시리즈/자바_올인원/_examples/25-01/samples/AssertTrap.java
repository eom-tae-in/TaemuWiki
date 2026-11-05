// assert 안에 "일"을 넣으면 -ea(테스트)와 운영(기본: 꺼짐)의 동작이 달라져요.
public class AssertTrap {
    static int attempts = 0;
    static String coupon = "  WELCOME ";

    /** 이름은 "확인"인데 상태도 바꿔요(앞뒤 공백 제거, 시도 횟수 증가). */
    static boolean validCoupon() {
        attempts++;
        coupon = coupon.trim();
        return !coupon.isEmpty();
    }

    public static void main(String[] args) {
        assert validCoupon() : "쿠폰 없음";
        System.out.println("쿠폰 [" + coupon + "] 확인 " + attempts + "번 → WELCOME 쿠폰 적용? " + coupon.equals("WELCOME"));
    }
}
