import java.util.*;
import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        ThreadPoolExecutor p = new ThreadPoolExecutor(3, 6, 10, TimeUnit.SECONDS, new ArrayBlockingQueue<>(4));
        List<Integer> firstWave = Collections.synchronizedList(new ArrayList<>());
        long t0 = System.nanoTime();
        int rejected = 0;
        for (int i = 1; i <= 15; i++) {
            final int k = i;
            try {
                p.execute(() -> {
                    if (System.nanoTime() - t0 < 500_000_000L) firstWave.add(k);
                    try { Thread.sleep(1000); } catch (InterruptedException e) { }
                });
            } catch (RejectedExecutionException e) { rejected++; }
        }
        p.shutdown();
        p.awaitTermination(10, TimeUnit.SECONDS);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        Collections.sort(firstWave);
        System.out.println((15 - rejected) + " " + rejected + " " + p.getLargestPoolSize() + " " + firstWave + " " + Math.round(ms / 1000.0) + "s");
    }
}
