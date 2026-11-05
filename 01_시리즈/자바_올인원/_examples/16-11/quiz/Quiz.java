import java.lang.ref.*;

/** 16-11 퀴즈 2 — 출력을 예측해 보세요. */
public class Quiz {
    static boolean gone(Reference<?> r) throws InterruptedException {
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(30); }
        return r.get() == null;
    }

    public static void main(String[] args) throws Exception {
        WeakReference<Integer> small = new WeakReference<>(Integer.valueOf(127));
        WeakReference<Integer> big = new WeakReference<>(Integer.valueOf(1000));
        WeakReference<String> literal = new WeakReference<>("hello");
        WeakReference<String> built = new WeakReference<>(new StringBuilder("hel").append("lo").toString());
        SoftReference<byte[]> soft = new SoftReference<>(new byte[1024]);
        System.out.println(gone(small) + " " + gone(big) + " " + gone(literal) + " " + gone(built) + " " + gone(soft));
    }
}
