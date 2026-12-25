package ch26;

import static kit.Kit.*;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 알림 회사가 300ms 만에 답해요. 트랜잭션 안에서 부를 때와 밖에서 부를 때, 연결 네 개로 스무 명을 받아요. */
public class HoldIt {
    static void notifyRider() { nap(300); }

    public static void main(String[] args) throws Exception {
        int[] w = {26, 14, 16}; row(w, "알림을 부르는 곳", "다 끝난 때", "성공", "연결을 못 얻음");
        for (boolean inside : new boolean[]{true, false}) try (var c = Lab.open(4)) {
            var db = c.getBean(JdbcTemplate.class); var tx = new TransactionTemplate(c.getBean(PlatformTransactionManager.class));
            var ok = new AtomicInteger(); var no = new AtomicInteger(); var go = new CountDownLatch(1);
            Runnable work = inside ? () -> {
                //#region inside
                tx.executeWithoutResult(s -> {
                    db.update("INSERT INTO note VALUES('반납')");
                    notifyRider();                  // 300ms 동안 연결을 쥐어요
                });
                //#endregion
            } : () -> {
                //#region outside
                tx.executeWithoutResult(s ->
                        db.update("INSERT INTO note VALUES('반납')"));
                notifyRider();                      // 연결은 이미 돌려줬어요
                //#endregion
            };
            try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
                long t0 = System.nanoTime(); for (int i = 0; i < 20; i++) pool.submit(() -> { go.await(); try { work.run(); ok.incrementAndGet(); } catch (Exception e) { no.incrementAndGet(); } return null; });
                go.countDown(); pool.shutdown(); pool.awaitTermination(30, TimeUnit.SECONDS);
                row(w, inside ? "트랜잭션 안" : "커밋한 뒤", Math.round((System.nanoTime() - t0) / 1e8) / 10.0 + "초", ok + "명", no + "명");
            }
        }
    }
}
