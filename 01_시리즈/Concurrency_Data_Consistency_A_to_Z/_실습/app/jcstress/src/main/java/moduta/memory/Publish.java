package moduta.memory;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.II_Result;
import static org.openjdk.jcstress.annotations.Expect.*;

/** 값을 쓰고 깃발을 올려요. 깃발을 본 사람이 옛 값을 볼 수 있을까요? r1은 깃발, r2는 값이에요. */
public class Publish {
    // #region plain
    @JCStressTest
    @Outcome(id = "1, 0", expect = ACCEPTABLE_INTERESTING,
             desc = "깃발은 봤는데 값은 옛것")
    @Outcome(expect = ACCEPTABLE, desc = "말이 되는 결과")
    @State
    public static class Plain {
        int price, ready;
        @Actor public void writer()             { price = 7; ready = 1; }
        @Actor public void reader(II_Result r)  { r.r1 = ready; r.r2 = price; }
    }
    // #endregion

    @JCStressTest
    @Outcome(id = "1, 0", expect = FORBIDDEN, desc = "깃발은 봤는데 값은 옛것")
    @Outcome(expect = ACCEPTABLE, desc = "말이 되는 결과")
    @State
    public static class VolatileFlag {
        int price; volatile int ready;
        @Actor public void writer()             { price = 7; ready = 1; }
        @Actor public void reader(II_Result r)  { r.r1 = ready; r.r2 = price; }
    }

    // #region wrongOrder
    @JCStressTest
    @Outcome(id = "1, 0", expect = ACCEPTABLE_INTERESTING,
             desc = "깃발은 봤는데 값은 옛것")
    @Outcome(expect = ACCEPTABLE, desc = "말이 되는 결과")
    @State
    public static class FlagFirst {
        int price; volatile int ready;
        @Actor public void writer()             { ready = 1; price = 7; }  // 깃발을 먼저 올림
        @Actor public void reader(II_Result r)  { r.r1 = ready; r.r2 = price; }
    }
    // #endregion
}
