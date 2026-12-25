package ch00;

import static kit.Kit.*;

import java.time.ZoneId;

/** 이 컴퓨터의 시간대로 켰을 때 두 방법이 무엇을 고르는지. */
public class Here {
    public static void main(String[] args) {
        var here = ZoneId.systemDefault();
        int[] w = {18, 14, 14, 14};
        row(w, here, "1밀리초 전", "정각", "1밀리초 뒤");
        Object[] a = {"  순간으로", 0, 0, 0}, b = {"  서버의 달력으로", 0, 0, 0};
        for (int i = 0; i < 3; i++) {
            var at = Midnight.CUT.plusMillis(i - 1);
            a[i + 1] = Midnight.byInstant(at); b[i + 1] = Midnight.byServerDate(at, here);
        }
        row(w, a); row(w, b);
    }
}
