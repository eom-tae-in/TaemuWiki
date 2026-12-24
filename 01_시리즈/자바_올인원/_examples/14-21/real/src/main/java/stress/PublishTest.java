package stress;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.II_Result;

/** 값을 쓰고 ready를 올리는 흔한 코드: ready를 봤는데 값이 0일 수 있을까요? */
@JCStressTest
@Outcome(id = {"0, 0", "0, 42", "1, 42"}, expect = Expect.ACCEPTABLE, desc = "순서대로")
@Outcome(id = "1, 0", expect = Expect.ACCEPTABLE_INTERESTING, desc = "ready는 봤는데 값은 아직 0")
@State
public class PublishTest {
    int value, ready;
    @Actor public void writer() { value = 42; ready = 1; }
    @Actor public void reader(II_Result r) { r.r1 = ready; r.r2 = value; }
}
