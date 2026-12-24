package quality.ch32;

import net.jqwik.api.*;
import net.jqwik.api.statistics.Statistics;

/** 어떤 값이 얼마나 나왔는지 세요. 통과했다는 말보다 먼저 볼 것이에요. */
class Inputs {
    // #region where
    static String where(long s) {
        if (s == 0) return "0초";
        if (s % 600 == 0) return "구간의 끝 (600의 배수)";
        if (s % 600 == 1) return "구간의 시작";
        return "구간 안쪽";
    }
    // #endregion

    // #region even
    @Property(edgeCases = EdgeCasesMode.NONE)
    void 고르게_뽑기(@ForAll("고르게") long s) {
        Statistics.collect(where(s));
    }
    @Provide Arbitrary<Long> 고르게() {
        return Arbitraries.longs().between(0, 100_000)
                .withDistribution(RandomDistribution.uniform());
    }
    // #endregion

    // #region near
    @Property(edgeCases = EdgeCasesMode.NONE)
    void 경계_근처도_뽑기(@ForAll("경계_근처도") long s) {
        Statistics.collect(where(s));
    }
    @Provide static Arbitrary<Long> 경계_근처도() {
        var near = Combinators.combine(Arbitraries.longs().between(0, 166),
                        Arbitraries.longs().between(-1, 1))
                .as((block, d) -> Math.max(0, block * 600 + d));
        return Arbitraries.frequencyOf(Tuple.of(1, near),
                Tuple.of(1, Arbitraries.longs().between(0, 100_000)));
    }
    // #endregion
}
