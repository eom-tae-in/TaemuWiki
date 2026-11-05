import java.util.concurrent.*;

public class Quiz {
    static final ThreadLocal<Integer> TL = ThreadLocal.withInitial(() -> 0);

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor();
        for (int i = 0; i < 3; i++) pool.submit(() -> TL.set(TL.get() + 1)).get();
        System.out.print(pool.submit(TL::get).get() + " ");
        System.out.print(TL.get() + " ");
        Thread t = new Thread(() -> System.out.print(TL.get() + " "));
        t.start(); t.join();
        pool.submit(TL::remove).get();
        System.out.println(pool.submit(TL::get).get());
        pool.shutdown();
    }
}
