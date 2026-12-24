package quality.ch32;

import java.util.*;
import java.util.function.LongPredicate;
import java.util.stream.LongStream;

/** 600초의 경계만 틀린 M1을, 같은 1,000개로 몇 번이나 잡는지 시드를 바꿔 가며 세요. jqwik 없이 직접 만든 생성기예요. */
public class Detect {
    static final LongPredicate wrong = s -> Fees.M1.price(s) != Fees.맞음.price(s);

    // #region detect
    static LongStream even(Random r, int n) { return r.longs(n, 0, 100_001); }
    static LongStream near(Random r, int n) {
        return LongStream.generate(() -> r.nextBoolean() ? r.nextLong(100_001)
                : Math.max(0, r.nextLong(167) * 600 + r.nextInt(3) - 1)).limit(n);
    }
    // #endregion
    public static void main(String[] args) {
        for (int n : new int[]{100, 1_000}) {
            int even = 0, near = 0;
            for (int seed = 0; seed < 1_000; seed++) {
                if (even(new Random(seed), n).anyMatch(wrong)) even++;
                if (near(new Random(seed), n).anyMatch(wrong)) near++;
            }
            System.out.printf("값 %,d개씩, 시드 1,000개: 고르게 뽑으면 %,d번, 경계 근처도 뽑으면 %,d번 잡음%n", n, even, near);
        }
    }
}
