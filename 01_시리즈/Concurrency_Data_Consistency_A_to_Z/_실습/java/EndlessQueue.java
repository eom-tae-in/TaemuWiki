import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 처리할 수 있는 양보다 두 배 빨리 요청이 와요. 줄에 끝이 없으면 어떻게 될까요? */
public class EndlessQueue {
    static void run(String name, ThreadPoolExecutor pool) throws Exception {
        var waits = new ConcurrentLinkedQueue<long[]>();
        int rejected = 0;
        long t0 = System.nanoTime();
        System.out.println(name);
        for (int i = 1; i <= 120; i++) {                       // 10ms마다 한 건, 모두 1.2초
            long asked = System.nanoTime();
            try {
                pool.execute(() -> {
                    waits.add(new long[]{(asked - t0) / 1_000_000, (System.nanoTime() - asked) / 1_000_000});
                    try { Thread.sleep(40); } catch (InterruptedException e) { }   // 두 스레드라 20ms에 한 건
                });
            } catch (RejectedExecutionException e) { rejected++; }
            if (i % 40 == 0) System.out.printf("   %3d건 도착: 줄에 선 요청 %d건%n", i, pool.getQueue().size());
            long next = t0 + i * 10_000_000L, left = next - System.nanoTime();
            if (left > 0) TimeUnit.NANOSECONDS.sleep(left);
        }
        pool.shutdown(); pool.awaitTermination(10, TimeUnit.SECONDS);
        long worst = waits.stream().mapToLong(w -> w[1]).max().orElse(0);
        System.out.printf("   시작한 요청 %d건, 거절 %d건, 시작까지 가장 오래 기다린 시간 %,dms%n", waits.size(), rejected, worst);
    }
    public static void main(String[] args) throws Exception {
        run("끝없는 줄 (newFixedThreadPool이 쓰는 줄)", (ThreadPoolExecutor) Executors.newFixedThreadPool(2));
        run("줄 5자리, 넘치면 거절", new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(5)));
        run("줄 5자리, 넘치면 부탁한 쪽이 직접", new ThreadPoolExecutor(2, 2, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(5), new ThreadPoolExecutor.CallerRunsPolicy()));
    }
}
