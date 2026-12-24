package lab;

import jakarta.persistence.*;
import java.util.*;
import java.util.concurrent.*;
import moduta.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 잠금 모드와 시간 한도가 실제 SQL에서 무엇이 되는지, 커밋한 뒤 번호가 바뀌는지 봐요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Bike.class) @Import(Sql.class)
public class LockModes {
    public static void main(String[] args) throws Exception {
        Lab.both(LockModes.class, (app, lab) -> {
            var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class)); var em = SharedEm.of(app);
            for (var mode : List.of(LockModeType.OPTIMISTIC, LockModeType.OPTIMISTIC_FORCE_INCREMENT, LockModeType.PESSIMISTIC_READ, LockModeType.PESSIMISTIC_WRITE)) {
                lab.reset("schema.sql"); Sql.SENT.clear();
                tx.executeWithoutResult(s -> em.find(Bike.class, new Bike.Id("A", "B17"), mode));
                Lab.say("%-27s SQL %d개, 읽기 뒤에 붙은 말: %-10s 커밋 뒤 번호: %s", mode, Sql.SENT.size(), tail(Sql.SENT.getFirst()), lab.bike("B17").replaceAll(".*·", ""));
            }
            // 남이 B17을 잠근 동안, 한도마다 얼마나 기다리다 어떻게 되는지
            for (Integer ms : new Integer[]{null, 1000, 0, -2}) {
                Sql.SENT.clear(); var held = new CountDownLatch(1); var done = new CountDownLatch(1);
                var owner = new Thread(() -> tx.executeWithoutResult(s -> {
                    lab.jdbc.sql("SELECT version_no FROM bike WHERE tenant_id='A' AND bike_id='B17' FOR UPDATE").query(Integer.class).single();
                    held.countDown(); try { done.await(8, TimeUnit.SECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); }
                }));
                owner.start(); held.await(3, TimeUnit.SECONDS);
                Map<String, Object> hint = ms == null ? Map.of() : Map.of("jakarta.persistence.lock.timeout", ms);
                long t = System.nanoTime();
                String result = Lab.outcome(() -> tx.execute(s -> { if (em.find(Bike.class, new Bike.Id("A", "B17"), LockModeType.PESSIMISTIC_WRITE, hint) == null) throw new Skipped(); return 0; }));
                double waited = (System.nanoTime() - t) / 1e9; done.countDown(); owner.join(5000);
                Lab.say("PESSIMISTIC_WRITE, 한도 %-8s 읽기 뒤에 붙은 말: %-32s %.1f초 뒤 %s", ms == null ? "안 적음" : ms == -2 ? "-2" : ms + "ms", tail(Sql.SENT.getFirst()), waited, result);
            }
        });
    }
    static class Skipped extends RuntimeException { }
    static String tail(String sql) { int i = sql.indexOf(" for "); return i < 0 ? "(없음)" : sql.substring(i + 1).replaceAll(" of [a-z0-9_]+", ""); }
    static class SharedEm { static EntityManager of(org.springframework.context.ApplicationContext app) { return org.springframework.orm.jpa.SharedEntityManagerCreator.createSharedEntityManager(app.getBean(EntityManagerFactory.class)); } }
}
