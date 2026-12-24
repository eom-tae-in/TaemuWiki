package study.ch11;

import org.junit.jupiter.api.Test;
import study.FeePolicy;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 임의의 초를 넣어 봐요. 최대 요금을 600원으로 묶은 구현이라 1,801초부터 틀려요. */
class SeedTests {
    static long capped(long over) { return Math.min(600, FeePolicy.price(over)); }

    // #region seed
    @Test void 임의의_초_다섯_개() {
        long seed = Long.getLong("seed", System.nanoTime());
        Random random = new Random(seed);
        for (int i = 0; i < 5; i++) {
            long over = random.nextLong(2400);
            assertEquals(FeePolicy.price(over), capped(over),
                    "seed=" + seed + " over=" + over);
        }
    }
    // #endregion
}
