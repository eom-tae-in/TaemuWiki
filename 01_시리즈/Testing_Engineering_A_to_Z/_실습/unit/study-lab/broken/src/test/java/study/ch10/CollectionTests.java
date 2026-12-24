package study.ch10;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** 기대는 [1구간, 2구간]이에요. 실제 원장을 바꿔 가며 어떤 검증이 알아채는지 봐요. */
class CollectionTests {
    static final List<Integer> ACTUAL = List.of(System.getProperty("ledger", "1,1,2").split(","))
            .stream().map(Integer::parseInt).toList();

    // #region lists
    @Test void contains()                    { assertThat(ACTUAL).contains(1, 2); }
    @Test void containsOnly()                { assertThat(ACTUAL).containsOnly(1, 2); }
    @Test void containsExactlyInAnyOrder()   { assertThat(ACTUAL).containsExactlyInAnyOrder(1, 2); }
    @Test void containsExactly()             { assertThat(ACTUAL).containsExactly(1, 2); }
    @Test void hasSize()                     { assertThat(ACTUAL).hasSize(2); }
    // #endregion
}
