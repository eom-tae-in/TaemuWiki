package quality.answers.ch32;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;

import java.util.*;
import java.util.function.BiFunction;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/** 연습문제 32. 밥값을 사람 수로 나눠요. */
class SplitTests {
    static final Map<String, BiFunction<Integer, Integer, List<Integer>>> WAYS = Map.of(
            "맞음", (won, n) -> IntStream.range(0, n).mapToObj(i -> won / n + (i < won % n ? 1 : 0)).toList(),
            "버림", (won, n) -> Collections.nCopies(n, won / n),
            "몰아주기", (won, n) -> IntStream.range(0, n).mapToObj(i -> won / n + (i == 0 ? won % n : 0)).toList(),
            "공짜", (won, n) -> Collections.nCopies(n, 0));
    final BiFunction<Integer, Integer, List<Integer>> split = WAYS.get(System.getProperty("split", "맞음"));

    // #region answer
    @Property void 합치면_처음_금액이다(@ForAll @IntRange(max = 100_000) int won, @ForAll @IntRange(min = 1, max = 20) int people) {
        assertEquals(won, split.apply(won, people).stream().mapToInt(i -> i).sum());
    }
    @Property void 가장_많이_낸_사람도_1원만_더_낸다(@ForAll @IntRange(max = 100_000) int won, @ForAll @IntRange(min = 1, max = 20) int people) {
        var paid = split.apply(won, people);
        assertTrue(Collections.max(paid) - Collections.min(paid) <= 1);
    }
    @Property void 사람_수만큼_나온다(@ForAll @IntRange(max = 100_000) int won, @ForAll @IntRange(min = 1, max = 20) int people) {
        assertEquals(people, split.apply(won, people).size());
    }
    // #endregion
}
