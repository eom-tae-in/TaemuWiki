package quality.ch32;

import net.jqwik.api.*;

import static org.junit.jupiter.api.Assertions.*;

/** 같은 시드로 다시 돌리면 같은 값이 나와요. 뽑는 범위를 바꾸면 같은 시드여도 값이 달라져요. */
class SeedReplay {
    // #region seed
    @Property(seed = "5882127342532250962", edgeCases = EdgeCasesMode.NONE)
    void 그때의_값을_다시_뽑는다(@ForAll("초과") long seconds) {
        assertEquals(Fees.맞음.price(seconds), Fees.M5.price(seconds));
    }
    @Provide Arbitrary<Long> 초과() {
        return Arbitraries.longs().between(0, Long.getLong("max", 100_000));
    }
    // #endregion
}
