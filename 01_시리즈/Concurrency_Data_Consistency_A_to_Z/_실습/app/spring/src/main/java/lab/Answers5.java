package lab;

import jakarta.persistence.*;
import java.util.List;
import java.util.concurrent.*;
import moduta.Bike;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 5부 연습문제의 답을 확인해요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = {Dock.class, Bike.class})
public class Answers5 {
    static final Object lock = new Object();
    public static void main(String[] args) throws Exception {
        Lab.both(Answers5.class, (app, lab) -> {
            var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class)); var em = LockModes.SharedEm.of(app);
            lab.reset("dock.sql");
            // 17: 자물쇠로 감쌌지만, 부른 쪽이 이미 트랜잭션을 열어 두었어요
            // #region wrapped
            Runnable take = () -> {
                synchronized (lock) {
                    tx.executeWithoutResult(s -> em.find(Dock.class, 1).takeOne());
                }
            };
            // #endregion
            Lab.say("락: 그대로 부르면 200번 중 한 대가 사라진 적 %d번", lost(lab, take));
            int wrapped = lost(lab, () -> tx.executeWithoutResult(s -> take.run()));
            Lab.say("락: 이미 열린 트랜잭션 안에서 부르면 200번 중 %d번", wrapped); Lab.must(wrapped > 0, "사라져야 해요");
            var strict = new TransactionTemplate(app.getBean(PlatformTransactionManager.class)); strict.setPropagationBehavior(TransactionTemplate.PROPAGATION_NEVER);
            Lab.say("락: NEVER로 막아 두면: %s", Lab.outcome(() -> tx.execute(s -> strict.execute(x -> 0))));
            // 18: 10분 전 화면이 본 번호 7을 들고 왔어요. 지금은 8이에요
            for (boolean compare : new boolean[]{false, true}) {
                lab.reset("schema.sql"); lab.jdbc.sql("UPDATE bike SET version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B17'").update();
                int fromScreen = 7;
                String result = Lab.outcome(() -> tx.execute(s -> {
                    var bike = em.find(Bike.class, new Bike.Id("A", "B17"));
                    if (compare && bike.version() != fromScreen) throw new OptimisticLockException("화면이 본 자전거와 달라요");
                    if (!compare) setVersion(bike, fromScreen);
                    bike.hold(); return 0;
                }));
                Lab.say("화면 번호: %-28s 결과 %-24s DB %s", compare ? "읽은 번호를 직접 견줌" : "엔티티의 번호를 7로 바꿔 둠", result, lab.bike("B17"));
                Lab.must(result.equals("성공") != compare, "직접 견줘야 막혀요");
            }
        });
    }
    static void setVersion(Bike bike, int v) {
        try { var f = Bike.class.getDeclaredField("version"); f.setAccessible(true); f.set(bike, v); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }
    static int lost(Lab lab, Runnable take) throws Exception {
        int lost = 0;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 200; i++) {
                lab.jdbc.sql("UPDATE dock SET bikes = 10 WHERE id = 1").update();
                var gate = new CyclicBarrier(2); Callable<Void> one = () -> { gate.await(); take.run(); return null; };
                for (var f : List.of(pool.submit(one), pool.submit(one))) f.get(5, TimeUnit.SECONDS);
                if (lab.jdbc.sql("SELECT bikes FROM dock WHERE id = 1").query(Integer.class).single() != 8) lost++;
            }
        }
        return lost;
    }
}
