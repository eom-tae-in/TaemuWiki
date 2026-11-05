import java.util.*;
import java.util.concurrent.*;

/** 퀴즈 2 확인: 100 ms씩 잠드는 작업 8개를 supplyAsync(기본 풀)로 — -XX:ActiveProcessorCount로 코어 수를 바꿔 실행 */
public class Quiz {
    public static void main(String[] args) {
        int cores = Runtime.getRuntime().availableProcessors();
        long t0 = System.nanoTime();
        List<CompletableFuture<Integer>> fs = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            final int k = i;
            fs.add(CompletableFuture.supplyAsync(() -> {
                try { Thread.sleep(100); } catch (InterruptedException e) { throw new RuntimeException(e); }
                return k;
            }));
        }
        fs.forEach(CompletableFuture::join);
        long ms = (System.nanoTime() - t0) / 1_000_000;
        System.out.println("코어 " + cores + "개 → 공용 풀 병렬도 " + ForkJoinPool.getCommonPoolParallelism() + ", 약 " + Math.round(ms / 100.0) * 100 + " ms");
    }
}
