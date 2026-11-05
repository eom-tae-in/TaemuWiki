import java.lang.ref.Cleaner;
import java.util.concurrent.atomic.AtomicInteger;

public class Quiz {
    static volatile Quiz saved;
    static final AtomicInteger calls = new AtomicInteger(), runs = new AtomicInteger();

    @Override
    @SuppressWarnings("removal")
    protected void finalize() { calls.incrementAndGet(); saved = this; }

    static void gc() throws InterruptedException {
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(100); }
    }

    public static void main(String[] args) throws Exception {
        new Quiz();
        gc();
        System.out.print(calls.get() + " " + (saved != null) + " ");
        saved = null;
        gc();
        System.out.print(calls.get() + " " + (saved != null) + " ");

        Cleaner cleaner = Cleaner.create();
        Object res = new Object();
        Cleaner.Cleanable c = cleaner.register(res, () -> runs.incrementAndGet());
        c.clean();
        c.clean();
        res = null;
        gc();
        System.out.println(runs.get());
    }
}
