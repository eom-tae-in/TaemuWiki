package interop.compiled;

import java.util.List;

/** 코틀린이 넘긴 목록을 고치는 자바 (18-13). */
public final class Meddler {
    private Meddler() {}

    // region add
    public static void scribble(List<String> books) {
        books.add("낙서");
    }
    // endregion

    // region set
    public static void replaceFirst(List<String> books) {
        books.set(0, "낙서");
    }
    // endregion

    // region null-call
    public static String shoutNull() {
        return NullChecksKt.shout(null);
    }
    // endregion

    // region wildcard
    public static int count(List<Pen> pens) {
        return VarianceShapesKt.readAll(pens);
    }
    // endregion
}
