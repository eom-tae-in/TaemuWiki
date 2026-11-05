import jdk.internal.misc.Unsafe;

/** 13-07 퀴즈 2 확인: 마크 워드의 아래 2비트 (실행: --add-exports java.base/jdk.internal.misc=ALL-UNNAMED) */
public class Quiz {
    static final Unsafe U = Unsafe.getUnsafe();
    static String bits(Object o) { long m = U.getLong(o, 0L) & 3; return m == 0 ? "00" : m == 1 ? "01" : m == 2 ? "10" : "11"; }

    public static void main(String[] args) throws Exception {
        Object o = new Object();
        System.out.print(bits(o) + " ");
        synchronized (o) {
            System.out.print(bits(o) + " ");
            o.wait(10);
            System.out.print(bits(o) + " ");
        }
        System.out.println(bits(o));
    }
}
