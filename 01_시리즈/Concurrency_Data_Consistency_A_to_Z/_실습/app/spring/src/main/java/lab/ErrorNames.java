package lab;

import java.sql.SQLException;
import java.util.*;
import java.util.concurrent.*;
import moduta.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.dao.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.transaction.*;
import org.springframework.transaction.support.*;

/** 실패를 하나씩 진짜로 일으켜서, 스프링이 어떤 이름으로 바꿔 주는지 적어요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Bike.class) @EnableJpaRepositories(basePackageClasses = Bikes.class)
public class ErrorNames {
    static Lab lab; static PlatformTransactionManager tm; static Bikes bikes;
    static TransactionTemplate tx(int level) { var t = new TransactionTemplate(tm); t.setIsolationLevel(level); return t; }
    static int change(String bike) { return lab.jdbc.sql("UPDATE bike SET version_no = version_no + 1 WHERE tenant_id='A' AND bike_id=?").param(bike).update(); }
    static void await(CountDownLatch l) { try { if (!l.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("기다리다 지침"); } catch (InterruptedException e) { throw new IllegalStateException(e); } }

    public static void main(String[] args) throws Exception {
        Lab.both(ErrorNames.class, (app, l) -> {
            lab = l; tm = app.getBean(PlatformTransactionManager.class); bikes = app.getBean(Bikes.class);
            var kinds = new LinkedHashMap<String, Callable<Throwable>>();
            kinds.put("교착", ErrorNames::deadlock);
            kinds.put("직렬화 실패", ErrorNames::serialization);
            kinds.put("잠금 시간 초과", ErrorNames::lockTimeout);
            kinds.put("버전 충돌(@Version)", ErrorNames::version);
            kinds.put("유일 제약 위반", () -> caught(() -> { insert("R1"); insert("R2"); }));
            kinds.put("외래키 위반", () -> caught(() -> lab.jdbc.sql("INSERT INTO approval VALUES ('A','R1','U1','APPROVE','k1','B99',8)").update()));
            kinds.put("연결을 못 빌림", ErrorNames::poolEmpty);
            kinds.put("쓰던 연결이 끊김", ErrorNames::broken);
            kinds.put("커밋 직전에 연결이 끊김", ErrorNames::brokenAtCommit);
            for (var k : kinds.entrySet()) {
                lab.reset("schema.sql"); Throwable e = k.getValue().call();
                if (e == null) { Lab.say("%-16s 오류 없음", k.getKey()); continue; }
                Lab.say("%-16s %-12s %-42s 할 일: %s", k.getKey(), code(e), e.getClass().getSimpleName(), Failure.of((RuntimeException) e));
            }
        }, "spring.datasource.hikari.maximum-pool-size=3", "spring.datasource.hikari.minimum-idle=3");
    }
    static void insert(String id) { lab.jdbc.sql("INSERT INTO approval VALUES ('A',?,'U1','APPROVE','k1','B17',8)").param(id).update(); }
    static Throwable caught(Runnable r) { try { r.run(); return null; } catch (RuntimeException e) { return e; } }
    static String code(Throwable e) {
        for (Throwable c = e; c != null; c = c.getCause()) if (c instanceof SQLException s && s.getSQLState() != null) return s.getSQLState() + (s.getErrorCode() != 0 ? "/" + s.getErrorCode() : "");
        return "-";
    }
    /** 두 트랜잭션을 나란히 돌리고, 실패한 쪽의 예외를 돌려줘요. */
    static Throwable either(Runnable a, Runnable b) throws Exception {
        try (var pool = Executors.newFixedThreadPool(2)) {
            var x = pool.submit(() -> caught(a)); var y = pool.submit(() -> caught(b));
            var one = x.get(15, TimeUnit.SECONDS); var two = y.get(15, TimeUnit.SECONDS); return one != null ? one : two;
        }
    }
    static Throwable deadlock() throws Exception {
        var gate = new CyclicBarrier(2);
        Runnable meet = () -> { try { gate.await(5, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); } };
        return either(() -> tx(-1).executeWithoutResult(s -> { change("B17"); meet.run(); change("B18"); }), () -> tx(-1).executeWithoutResult(s -> { change("B18"); meet.run(); change("B17"); }));
    }
    static Throwable serialization() {
        return caught(() -> tx(TransactionDefinition.ISOLATION_REPEATABLE_READ).executeWithoutResult(s -> {
            lab.bike("B17"); var t = new Thread(() -> change("B17")); t.start(); try { t.join(3000); } catch (InterruptedException e) { throw new IllegalStateException(e); }
            change("B17");
        }));
    }
    static Throwable lockTimeout() throws Exception {
        var held = new CountDownLatch(1); var done = new CountDownLatch(1);
        return either(() -> tx(-1).executeWithoutResult(s -> { change("B17"); held.countDown(); await(done); }),
                () -> { await(held); try { change("B17"); } finally { done.countDown(); } });
    }
    static Throwable version() {
        return caught(() -> tx(-1).executeWithoutResult(s -> {
            var bike = bikes.findById(new Bike.Id("A", "B17")).orElseThrow();
            var t = new Thread(() -> change("B17")); t.start(); try { t.join(3000); } catch (InterruptedException e) { throw new IllegalStateException(e); }
            bike.hold();
        }));
    }
    static Throwable poolEmpty() throws Exception {
        var all = new CountDownLatch(3); var done = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(3)) {
            for (int i = 0; i < 3; i++) pool.submit(() -> tx(-1).executeWithoutResult(s -> { lab.bike("B17"); all.countDown(); await(done); }));
            await(all); var e = caught(() -> tx(-1).executeWithoutResult(s -> lab.bike("B17"))); done.countDown(); return e;
        }
    }
    static void killMe() {
        long id = lab.jdbc.sql(lab.mysql() ? "SELECT CONNECTION_ID()" : "SELECT pg_backend_pid()").query(Long.class).single();
        var t = new Thread(() -> { if (lab.mysql()) lab.jdbc.sql("KILL " + id).update(); else lab.jdbc.sql("SELECT pg_terminate_backend(" + id + ")").query(Boolean.class).single(); });
        t.start(); try { t.join(3000); Thread.sleep(100); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    static Throwable broken() { return caught(() -> tx(-1).executeWithoutResult(s -> { change("B17"); killMe(); change("B18"); })); }
    static Throwable brokenAtCommit() { return caught(() -> tx(-1).executeWithoutResult(s -> { change("B17"); killMe(); })); }
}
