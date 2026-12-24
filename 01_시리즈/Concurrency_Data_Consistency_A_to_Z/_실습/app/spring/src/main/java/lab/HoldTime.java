package lab;

import java.util.*;
import java.util.concurrent.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 행을 잠근 채 외부 호출을 하면, 상관없는 자전거의 요청까지 얼마나 기다리는지 재요. */
@Configuration @EnableAutoConfiguration
public class HoldTime {
    static final int CALL_MS = 300;
    static void callDevice() { try { Thread.sleep(CALL_MS); } catch (InterruptedException e) { throw new IllegalStateException(e); } }   // 장치 호출 흉내

    static void bothWays(Lab lab, TransactionTemplate tx) throws Exception {
        // #region inside
        Runnable callInside = () -> tx.executeWithoutResult(s -> {
            lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = 'A'"
                    + " AND bike_id = 'B17' FOR UPDATE").query(Integer.class).single();
            callDevice();                                   // 잠근 채 0.3초
        });
        // #endregion
        // #region outside
        Runnable callOutside = () -> {
            callDevice();                                   // 먼저 묻고
            tx.executeWithoutResult(s ->                    // 짧게 잠가요
                lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id = 'A'"
                        + " AND bike_id = 'B17' FOR UPDATE")
                        .query(Integer.class).single());
        };
        // #endregion
        measure(lab, tx, "잠근 채 외부 호출", callInside);
        measure(lab, tx, "외부 호출 뒤에 잠금", callOutside);
    }
    static void measure(Lab lab, TransactionTemplate tx, String name, Runnable b17) throws Exception {
        try (var pool = Executors.newFixedThreadPool(6)) {
            long start = System.nanoTime(); var busy = new ArrayList<Future<Long>>();
            for (int i = 0; i < 5; i++) busy.add(pool.submit(() -> { b17.run(); return System.nanoTime() - start; }));
            Thread.sleep(50);                                     // 다섯 요청이 먼저 들어온 뒤에
            long t = System.nanoTime();
            var other = pool.submit(() -> { tx.executeWithoutResult(s -> lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B18' FOR UPDATE").query(Integer.class).single()); return System.nanoTime() - t; });
            long last = 0; for (var f : busy) last = Math.max(last, f.get(10, TimeUnit.SECONDS));
            Lab.say("%-14s B17 요청 5건이 모두 끝나기까지 %.1f초, 그사이 온 B18 요청 하나는 %.1f초", name, last / 1e9, other.get(10, TimeUnit.SECONDS) / 1e9);
        }
    }
    public static void main(String[] args) throws Exception {
        Lab.both(HoldTime.class, (app, lab) -> bothWays(lab, new TransactionTemplate(app.getBean(PlatformTransactionManager.class))),
                "spring.datasource.hikari.maximum-pool-size=5", "spring.datasource.hikari.minimum-idle=5");
    }
}
