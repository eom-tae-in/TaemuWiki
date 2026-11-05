import java.lang.management.ManagementFactory;
import java.util.function.Supplier;

public class Quiz {
    static class A { int x; }
    static class B { long x; }
    static class C { int x; byte y; }

    static final com.sun.management.ThreadMXBean T = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    static long size(Supplier<?> s) {                 // 이 스레드가 할당한 바이트 ÷ 개수
        Object[] keep = new Object[100_000];
        for (int i = 0; i < 1000; i++) s.get();
        long b0 = T.getCurrentThreadAllocatedBytes();
        for (int i = 0; i < keep.length; i++) keep[i] = s.get();
        return (T.getCurrentThreadAllocatedBytes() - b0) / keep.length;
    }

    public static void main(String[] args) {
        System.out.println(size(A::new) + " " + size(B::new) + " " + size(C::new) + " "
                + size(() -> new long[0]) + " " + size(() -> new boolean[4]));
    }
}
