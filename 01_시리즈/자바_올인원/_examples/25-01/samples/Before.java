// 고치기 전: 실제로 흔히 보는 모양을 일부러 재현한 "동작은 하는" 코드예요.
public class Before {

    // 주문 금액 계산 (g: 등급, a: 금액, c: 쿠폰, f: 첫 주문, e: 빠른 배송)
    public static long calc(String g, long a, boolean c, boolean f, boolean e) {
        long r = a;
        if (g != null) {
            if (g.equals("VIP")) {
                if (a >= 30_000) {
                    r = a - a * 10 / 100;
                }
            } else {
                if (g.equals("GOLD")) {
                    if (a >= 30_000) {
                        r = a - a * 5 / 100;
                    }
                }
            }
        }
        if (f) {
            r = r - 5_000;
        } else {
            if (c) {
                if (r >= 20_000) {
                    r = r - 3_000;
                }
            }
        }
        if (r < 0) {
            r = 0;
        }
        // 배송비
        if (g != null && g.equals("VIP")) {
            // VIP는 무료
        } else {
            if (r >= 50_000) {
                // 무료
            } else {
                r = r + 3_000;
            }
        }
        if (e) {
            r = r + 2_500;
        }
        return r;
    }

    // 화면에 보여 줄 배송 안내 문구
    public static String label(String g, long a, boolean c, boolean f) {
        long r = a;
        if (g != null && g.equals("VIP") && a >= 30_000) r = a - a * 10 / 100;
        if (g != null && g.equals("GOLD") && a >= 30_000) r = a - a * 5 / 100;
        if (f) r = r - 5_000;
        else if (c && r >= 20_000) r = r - 3_000;
        if (r < 0) r = 0;
        if ((g != null && g.equals("VIP")) || r >= 50_000) return "무료 배송";
        return "배송비 3,000원";
    }
}
