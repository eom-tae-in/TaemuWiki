package moduta.memory;

import org.openjdk.jcstress.annotations.*;
import org.openjdk.jcstress.infra.results.I_Result;
import static org.openjdk.jcstress.annotations.Expect.*;

/** 새 객체를 보통 변수에 담아 건네요. 받은 쪽이 덜 만들어진 객체를 볼 수 있을까요? */
public class HandOver {
    static class PlainPrice { int a, b, c, d; PlainPrice(int v) { a = v; b = v; c = v; d = v; } }
    static class FinalPrice { final int a, b, c, d; FinalPrice(int v) { a = v; b = v; c = v; d = v; } }

    @JCStressTest
    @Outcome(id = "-1", expect = ACCEPTABLE, desc = "아직 못 받음")
    @Outcome(id = "4", expect = ACCEPTABLE, desc = "다 만들어진 객체")
    @Outcome(expect = ACCEPTABLE_INTERESTING, desc = "덜 만들어진 객체")
    @State
    public static class PlainFields {
        int v = 1; PlainPrice p;
        @Actor public void writer() { p = new PlainPrice(v); }
        @Actor public void reader(I_Result r) {
            var o = p; r.r1 = o == null ? -1 : o.a + o.b + o.c + o.d;
        }
    }

    @JCStressTest
    @Outcome(id = "-1", expect = ACCEPTABLE, desc = "아직 못 받음")
    @Outcome(id = "4", expect = ACCEPTABLE, desc = "다 만들어진 객체")
    @Outcome(expect = FORBIDDEN, desc = "덜 만들어진 객체")
    @State
    public static class FinalFields {
        int v = 1; FinalPrice p;
        @Actor public void writer() { p = new FinalPrice(v); }
        @Actor public void reader(I_Result r) {
            var o = p; r.r1 = o == null ? -1 : o.a + o.b + o.c + o.d;
        }
    }
}
