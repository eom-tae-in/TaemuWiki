package stress;

import java.util.concurrent.atomic.AtomicInteger;
import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.I_Result;

@JCStressTest
@Outcome(id = "2", expect = Expect.ACCEPTABLE, desc = "두 증가 모두 반영")
@Outcome(id = "1", expect = Expect.FORBIDDEN,  desc = "증가 하나를 잃음")
@State
public class AtomicIncrementTest {
    final AtomicInteger x = new AtomicInteger();
    @Actor public void actor1() { x.incrementAndGet(); }
    @Actor public void actor2() { x.incrementAndGet(); }
    @Arbiter public void arbiter(I_Result r) { r.r1 = x.get(); }
}
