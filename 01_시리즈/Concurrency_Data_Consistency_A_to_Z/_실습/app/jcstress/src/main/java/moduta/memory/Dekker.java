package moduta.memory;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.II_Result;
import static org.openjdk.jcstress.annotations.Expect.*;

/** 둘 다 "나 왔어"를 쓰고 상대를 확인해요. 둘 다 "아무도 없네"라고 할 수 있을까요? */
public class Dekker {
    // #region plain
    @JCStressTest
    @Outcome(id = "0, 0", expect = ACCEPTABLE_INTERESTING,
             desc = "둘 다 상대를 못 봤어요")
    @Outcome(expect = ACCEPTABLE, desc = "적어도 한쪽은 봤어요")
    @State
    public static class Plain {
        int a, b;
        @Actor public void left(II_Result r)  { a = 1; r.r1 = b; }
        @Actor public void right(II_Result r) { b = 1; r.r2 = a; }
    }
    // #endregion

    @JCStressTest
    @Outcome(id = "0, 0", expect = FORBIDDEN, desc = "둘 다 상대를 못 봤어요")
    @Outcome(expect = ACCEPTABLE, desc = "적어도 한쪽은 봤어요")
    @State
    public static class Volatile {
        volatile int a, b;
        @Actor public void left(II_Result r)  { a = 1; r.r1 = b; }
        @Actor public void right(II_Result r) { b = 1; r.r2 = a; }
    }
}
