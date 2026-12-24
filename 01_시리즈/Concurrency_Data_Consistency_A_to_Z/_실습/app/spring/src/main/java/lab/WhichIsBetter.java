package lab;

import jakarta.persistence.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.function.IntConsumer;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 모두 성공할 때까지: 몰리는 정도와 읽고 쓰는 사이의 시간을 바꿔 가며, 걸린 시간과 다시 한 횟수를 재요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Gauge.class)
public class WhichIsBetter {
    static final int WORKERS = 8, EACH = 20;
    static void think(int ms) { if (ms > 0) try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }

    public static void main(String[] args) throws Exception {
        Lab.both(WhichIsBetter.class, (app, lab) -> {
            var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class)); var em = LockModes.SharedEm.of(app);
            for (int rows : new int[]{100, 1}) for (int ms : new int[]{0, 20}) {
                var retries = new AtomicInteger();
                IntConsumer version = id -> {
                    while (true) try {
                        tx.executeWithoutResult(s -> { var g = em.find(Gauge.class, id); think(ms); g.amount++; }); return;
                    } catch (OptimisticLockingFailureException e) { retries.incrementAndGet(); }
                };
                IntConsumer locking = id -> tx.executeWithoutResult(s -> { var g = em.find(Gauge.class, id, LockModeType.PESSIMISTIC_WRITE); think(ms); g.amount++; });
                IntConsumer oneSql = id -> { think(ms); lab.jdbc.sql("UPDATE gauge SET amount = amount + 1 WHERE id = ?").param(id).update(); };
                var line = new ArrayList<String>();
                for (var way : List.of(version, locking, oneSql)) {
                    lab.reset("dock.sql"); for (int i = 1; i <= rows; i++) lab.jdbc.sql("INSERT INTO gauge VALUES (?, 0, 0)").param(i).update();
                    retries.set(0); double seconds = run(rows, way);
                    int sum = lab.jdbc.sql("SELECT SUM(amount) FROM gauge").query(Integer.class).single();
                    Lab.must(sum == WORKERS * EACH, "합계 " + sum);
                    line.add("%.1f초".formatted(seconds) + (way == version ? "(다시 %d번)".formatted(retries.get()) : ""));
                }
                Lab.say("행 %3d개, 읽고 쓰는 사이 %2dms  @Version %-18s 먼저 잠금 %-8s UPDATE 하나 %s", rows, ms, line.get(0), line.get(1), line.get(2));
            }
        });
    }
    static double run(int rows, IntConsumer way) throws Exception {
        try (var pool = Executors.newFixedThreadPool(WORKERS)) {
            var gate = new CyclicBarrier(WORKERS + 1); var all = new ArrayList<Future<?>>();
            for (int w = 0; w < WORKERS; w++) {
                var random = new Random(w);
                all.add(pool.submit(() -> { gate.await(); for (int i = 0; i < EACH; i++) way.accept(1 + random.nextInt(rows)); return null; }));
            }
            gate.await(); long t = System.nanoTime(); for (var f : all) f.get(60, TimeUnit.SECONDS); return (System.nanoTime() - t) / 1e9;
        }
    }
}
