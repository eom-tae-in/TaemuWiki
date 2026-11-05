import java.util.*;
import java.util.concurrent.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        for (int kind = 0; kind < 2; kind++) {
            ScheduledExecutorService s = Executors.newSingleThreadScheduledExecutor();
            List<Long> starts = Collections.synchronizedList(new ArrayList<>());
            CountDownLatch four = new CountDownLatch(4);
            long t0 = System.nanoTime();
            Runnable r = () -> {
                if (starts.size() < 4) starts.add(System.nanoTime());
                long until = System.nanoTime() + 30_000_000L; while (System.nanoTime() < until) { }  // 30 ms 작업
                four.countDown();
            };
            if (kind == 0) s.scheduleAtFixedRate(r, 0, 100, TimeUnit.MILLISECONDS);
            else s.scheduleWithFixedDelay(r, 0, 100, TimeUnit.MILLISECONDS);
            four.await();
            s.shutdownNow();
            long first = starts.get(0);
            List<Long> rel = starts.stream().map(x -> Math.round((x - first) / 1e7) * 10).toList();   // 첫 시작 기준, 10 ms 단위
            System.out.print(rel + (kind == 0 ? " " : "\n"));
        }
    }
}
