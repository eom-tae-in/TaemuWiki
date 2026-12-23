import jdk.internal.misc.Unsafe;

/** 13-07 예측해 보기 확인: 스레드 둘이 "차례로" 잠글 때와 "겹쳐서" 잠글 때 (실행: --add-exports java.base/jdk.internal.misc=ALL-UNNAMED) */
public class Predict {
    static final Unsafe U = Unsafe.getUnsafe();
    static String bits(Object o) { long m = U.getLong(o, 0L) & 3; return m == 0 ? "00" : m == 1 ? "01" : m == 2 ? "10" : "11"; }

    public static void main(String[] args) throws Exception {
        Object o = new Object();
        Runnable lock = () -> { synchronized (o) { System.out.print(bits(o) + " "); } };

        // (가) 차례로: A가 완전히 끝난 뒤 B
        Thread a = new Thread(lock, "A"); a.start(); a.join();
        Thread b = new Thread(lock, "B"); b.start(); b.join();
        System.out.println(bits(o));

        // (나) 겹쳐서: main이 쥐고 있는 동안 C가 기다림
        Thread c = new Thread(lock, "C");
        synchronized (o) {
            c.start();
            while (c.getState() != Thread.State.BLOCKED) Thread.onSpinWait();
            System.out.print(bits(o) + " ");
        }
        c.join();
        System.out.println(bits(o));
    }
}
