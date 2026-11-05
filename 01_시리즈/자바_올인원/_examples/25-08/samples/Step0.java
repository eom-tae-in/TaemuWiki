// 0단계: 손대기 전의 주차 요금 계산(실제로 흔한 모양을 재현)
public class Step0 {
    public static long fee(String t, int m, boolean w, boolean c, int lv) {
        long f = 0;
        if (t.equals("CAR")) {
            if (m > 30) {
                f = ((m - 30 + 9) / 10) * 1000L;
                if (w) {
                    if (f > 36000) f = 36000;
                } else {
                    if (f > 30000) f = 30000;
                }
            }
        } else if (t.equals("TRUCK")) {
            if (m > 10) {
                f = ((m - 10 + 9) / 10) * 2000L;
                if (w) {
                    if (f > 60000) f = 60000;
                } else {
                    if (f > 50000) f = 50000;
                }
            }
        } else if (t.equals("EV")) {
            if (m > 30) {
                f = ((m - 30 + 9) / 10) * 500L;
                if (w) {
                    if (f > 18000) f = 18000;
                } else {
                    if (f > 15000) f = 15000;
                }
            }
        }
        if (lv == 1) f = f - f * 10 / 100;
        if (lv == 2) f = f - f * 20 / 100;
        if (c) {
            f = f - 2000;
            if (f < 0) f = 0;
        }
        f = (f + 99) / 100 * 100;
        return f;
    }
}
