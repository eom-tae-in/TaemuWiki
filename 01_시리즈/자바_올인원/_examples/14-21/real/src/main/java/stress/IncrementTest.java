package stress;

import org.openjdk.jcstress.annotations.Actor;
import org.openjdk.jcstress.annotations.Arbiter;
import org.openjdk.jcstress.annotations.Expect;
import org.openjdk.jcstress.annotations.JCStressTest;
import org.openjdk.jcstress.annotations.Outcome;
import org.openjdk.jcstress.annotations.State;
import org.openjdk.jcstress.infra.results.I_Result;

/** 본문의 시험: 두 스레드가 x++을 한 번씩 */
@JCStressTest
@Outcome(id = "2", expect = Expect.ACCEPTABLE,             desc = "두 증가 모두 반영")
@Outcome(id = "1", expect = Expect.ACCEPTABLE_INTERESTING, desc = "증가 하나를 잃음")
@State
public class IncrementTest {
    int x;
    @Actor public void actor1() { x++; }
    @Actor public void actor2() { x++; }
    @Arbiter public void arbiter(I_Result r) { r.r1 = x; }
}
