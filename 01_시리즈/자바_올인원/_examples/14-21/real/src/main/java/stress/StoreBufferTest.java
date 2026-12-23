package stress;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.II_Result;

/** 서로 자기 깃발을 올린 뒤 상대 깃발을 봐요. 둘 다 0을 볼 수 있을까요?(13-09) */
@JCStressTest
@Outcome(id = {"0, 1", "1, 0", "1, 1"}, expect = Expect.ACCEPTABLE, desc = "한쪽이라도 상대를 봄")
@Outcome(id = "0, 0", expect = Expect.ACCEPTABLE_INTERESTING, desc = "둘 다 상대를 못 봄 — 순서가 바뀐 것처럼 보임")
@State
public class StoreBufferTest {
    int x, y;
    @Actor public void actor1(II_Result r) { x = 1; r.r1 = y; }
    @Actor public void actor2(II_Result r) { y = 1; r.r2 = x; }
}
