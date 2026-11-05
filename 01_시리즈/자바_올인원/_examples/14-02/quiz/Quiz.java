import java.util.List;
import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ExecutorService ex = Executors.newSingleThreadExecutor();
        Future<?> f1 = ex.submit(() -> {                 // 인터럽트를 무시하고 500 ms 동안 돎
            long until = System.nanoTime() + 500_000_000L;
            while (System.nanoTime() < until) { }
        });
        Future<?> f2 = ex.submit(() -> System.out.print("f2 실행 "));
        Thread.sleep(50);
        List<Runnable> pending = ex.shutdownNow();
        System.out.print(pending.size() + " " + ex.isShutdown() + " " + ex.isTerminated() + " ");
        System.out.print(ex.awaitTermination(100, TimeUnit.MILLISECONDS) + " " + f2.isDone() + " ");
        System.out.println(ex.awaitTermination(1, TimeUnit.SECONDS) + " " + f1.isDone());
    }
}
