import java.io.IOException;
import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ExecutorService ex = Executors.newSingleThreadExecutor();
        Future<Integer> a = ex.submit(() -> { Thread.sleep(200); return 1; });
        Future<Integer> b = ex.submit(() -> 2);
        System.out.print(a.state() + " " + b.state() + " ");
        b.cancel(false);
        System.out.print(b.state() + " ");
        System.out.print(a.get() + " " + a.state() + " ");
        try { b.get(); } catch (CancellationException e) { System.out.print("CE "); }
        Future<Integer> c = ex.submit(() -> { throw new IOException("x"); });
        try { c.get(); } catch (ExecutionException e) { System.out.println(e.getCause().getClass().getSimpleName() + " " + c.state()); }
        ex.shutdown();
    }
}
