import java.nio.ByteBuffer;
import java.util.*;

public class Quiz {
    static String hit(Runnable r) {
        try { r.run(); return "OK"; }
        catch (OutOfMemoryError e) { return e.getMessage().split(" ")[0]; }
    }

    public static void main(String[] args) {
        List<Object> keep = new ArrayList<>();
        System.out.println(String.join(" / ",
                hit(() -> keep.add(new byte[40 << 20])),
                hit(() -> keep.add(new byte[40 << 20])),
                hit(() -> keep.add(ByteBuffer.allocateDirect(40 << 20))),
                hit(() -> keep.add(new long[Integer.MAX_VALUE])),
                hit(() -> { keep.clear(); keep.add(new byte[40 << 20]); })));
    }
}
