import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 풀은 스레드를 늘리기 전에 줄부터 세워요. 작업 8개가 어디로 가는지 봐요. */
public class PoolOrder {
    public static void main(String[] args) throws Exception {
        // #region pool
        var pool = new ThreadPoolExecutor(
                2, 4,                               // 평소 2명, 바쁘면 4명까지
                1, TimeUnit.SECONDS,                // 늘어난 사람은 1초 놀면 퇴근
                new ArrayBlockingQueue<>(2),        // 줄은 두 자리
                new ThreadPoolExecutor.AbortPolicy());   // 자리가 없으면 거절
        // #endregion
        var open = new CountDownLatch(1);
        for (int i = 1; i <= 8; i++) {
            int threads = pool.getPoolSize(), queued = pool.getQueue().size();
            String where;
            try {
                pool.execute(() -> { try { open.await(); } catch (InterruptedException e) { } });
                where = pool.getPoolSize() > threads ? (threads < 2 ? "기본 스레드가 바로 시작" : "스레드를 늘려서 시작")
                        : pool.getQueue().size() > queued ? "줄에서 대기" : "?";
            } catch (RejectedExecutionException e) { where = "거절"; }
            System.out.printf("작업 %d: %-14s (스레드 %d, 줄 %d)%n", i, where, pool.getPoolSize(), pool.getQueue().size());
        }
        open.countDown(); pool.shutdown(); pool.awaitTermination(3, TimeUnit.SECONDS);
    }
}
