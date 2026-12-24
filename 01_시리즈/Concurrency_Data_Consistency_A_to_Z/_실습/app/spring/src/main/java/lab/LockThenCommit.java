package lab;

import jakarta.persistence.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.locks.*;
import org.hibernate.resource.jdbc.spi.StatementInspector;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;
import org.springframework.context.annotation.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.*;

/** 자물쇠가 커밋보다 먼저 풀리는지, 커밋까지 감싸는지에 따라 결과가 어떻게 달라지는지 봐요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Dock.class) @Import(LockThenCommit.Taking.class)
public class LockThenCommit {
    @Service
    static class Taking {
        @PersistenceContext EntityManager em;
        final Lock lock = new ReentrantLock();
        final TransactionTemplate tx;
        Taking(PlatformTransactionManager m) { tx = new TransactionTemplate(m); }

        // #region inside
        @Transactional                       // 트랜잭션이 바깥
        void lockInside() {
            lock.lock();                     // 자물쇠가 안쪽
            try {
                say("락 얻음");                                                      // 기록
                takeOne();
            } finally {
                say("락 놓음");                                                      // 기록
                lock.unlock();
            }
        }                                    // 커밋은 여기서 나간 뒤에
        // #endregion
        // #region outside
        void lockOutside() {
            lock.lock();                     // 자물쇠가 바깥
            try {
                say("락 얻음");                                                      // 기록
                tx.executeWithoutResult(s -> takeOne());    // 커밋까지 안에서
            } finally {
                say("락 놓음");                                                      // 기록
                lock.unlock();
            }
        }
        // #endregion
        void takeOne() {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void beforeCommit(boolean readOnly) { em.flush(); first.pause(); }
                @Override public void afterCommit() { say("커밋"); }
            });
            var dock = em.find(Dock.class, 1);
            say("읽기 " + dock.bikes);
            first.read();
            dock.takeOne();
        }
    }

    static final List<String> events = Collections.synchronizedList(new ArrayList<>());
    static void say(String what) { events.add(Thread.currentThread().getName() + " " + what); }

    /** 먼저 온 A가 커밋하기 직전에, B가 읽을 때까지 최대 0.5초 기다려 줘요. B가 못 들어오면 그냥 커밋해요. */
    static class First {
        CountDownLatch bRead = new CountDownLatch(1), aIn = new CountDownLatch(1);
        void read() { if (name().equals("B")) bRead.countDown(); else aIn.countDown(); }
        void pause() { if (name().equals("A")) try { bRead.await(500, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
        String name() { return Thread.currentThread().getName(); }
    }
    static First first = new First();

    @Bean HibernatePropertiesCustomizer log() {
        return p -> p.put("hibernate.session_factory.statement_inspector", (StatementInspector) sql -> { if (sql.startsWith("update")) say("UPDATE 보냄"); return sql; });
    }

    public static void main(String[] args) throws Exception {
        Lab.both(LockThenCommit.class, (app, lab) -> {
            var t = app.getBean(Taking.class);
            show(lab, "자물쇠가 트랜잭션 안쪽", 9, t::lockInside);
            show(lab, "자물쇠가 트랜잭션 바깥쪽", 8, t::lockOutside);
            repeat(lab, "안쪽", t::lockInside);
            repeat(lab, "바깥쪽", t::lockOutside);
        });
    }
    static void show(Lab lab, String name, int expected, Runnable take) throws Exception {
        lab.reset("dock.sql"); events.clear(); first = new First();
        var a = new Thread(take, "A"); var b = new Thread(take, "B");
        a.start(); first.aIn.await(3, TimeUnit.SECONDS); b.start(); a.join(5000); b.join(5000);
        int left = left(lab);
        Lab.say("%s: 10대에서 두 번 뺀 뒤 %d대", name, left);
        Lab.say("  %s", String.join(" → ", events));
        Lab.must(left == expected, name);
    }
    static void repeat(Lab lab, String name, Runnable take) throws Exception {
        first = new First() { @Override void read() { } @Override void pause() { } };     // 순서를 강제하지 않아요
        int lost = 0, rounds = 200;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < rounds; i++) {
                lab.jdbc.sql("UPDATE dock SET bikes = 10 WHERE id = 1").update();
                var gate = new CyclicBarrier(2);
                Callable<Void> one = () -> { gate.await(); take.run(); return null; };
                for (var f : List.of(pool.submit(one), pool.submit(one))) f.get(5, TimeUnit.SECONDS);
                if (left(lab) != 8) lost++;
            }
        }
        Lab.say("순서를 강제하지 않고 %d번, 자물쇠 %s: 한 대가 사라진 적 %d번", rounds, name, lost);
        if (name.equals("바깥쪽")) Lab.must(lost == 0, "바깥쪽은 0번이어야 해요");
    }
    static int left(Lab lab) { return lab.jdbc.sql("SELECT bikes FROM dock WHERE id = 1").query(Integer.class).single(); }
}
