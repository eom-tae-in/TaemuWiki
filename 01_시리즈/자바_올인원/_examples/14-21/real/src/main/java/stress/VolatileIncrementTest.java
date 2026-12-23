package stress;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.I_Result;

/** 변형 과제 2: volatile을 붙이면 잃어버린 증가가 사라질까? 여기서는 1을 FORBIDDEN으로 적어 "고쳤다"고 주장해 봐요 */
@JCStressTest
@Outcome(id = "2", expect = Expect.ACCEPTABLE, desc = "두 증가 모두 반영")
@Outcome(id = "1", expect = Expect.FORBIDDEN,  desc = "volatile이면 안 나와야 한다는 주장")
@State
public class VolatileIncrementTest {
    volatile int x;
    @Actor public void actor1() { x++; }
    @Actor public void actor2() { x++; }
    @Arbiter public void arbiter(I_Result r) { r.r1 = x; }
}
