import java.util.*;

/** 살아 있는 객체를 많이 둔 채 계속 새로 만들어요. GC마다 멈춤을 비교하려는 부하예요. */
public class Pause {
    public static void main(String[] args) {
        int live = 2_000_000;
        var bikes = new long[live][];
        for (int i = 0; i < live; i++) bikes[i] = new long[]{i, 7, 0, 0};     // 계속 살아 있는 약 110MB
        var r = new Random(1);
        long end = System.nanoTime() + 6_000_000_000L, made = 0, worst = 0, last = System.nanoTime();
        while (last < end) {
            for (int i = 0; i < 1_000; i++) bikes[r.nextInt(live)] = new long[]{i, 8, 0, 0};
            made += 1_000;
            long now = System.nanoTime(); worst = Math.max(worst, now - last); last = now;
        }
        System.out.printf("만든 객체 %,d만 개, 1,000개를 만드는 가장 긴 시간 %.1f ms%n", made / 10_000, worst / 1e6);
    }
}
