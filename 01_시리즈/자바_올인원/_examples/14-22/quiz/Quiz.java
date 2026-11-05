import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1);
        Future<?> f = pool.submit(() -> {
            try { Thread.sleep(1000); } catch (InterruptedException e) { System.out.print("I "); }
        });
        try { f.get(100, TimeUnit.MILLISECONDS); } catch (TimeoutException e) { System.out.print("T "); }
        Future<String> g = pool.submit(() -> "next");
        try { System.out.print(g.get(100, TimeUnit.MILLISECONDS)); } catch (TimeoutException e) { System.out.print("T2 "); }
        f.cancel(true);
        System.out.println(g.get(100, TimeUnit.MILLISECONDS));
        pool.shutdown();
    }
}
