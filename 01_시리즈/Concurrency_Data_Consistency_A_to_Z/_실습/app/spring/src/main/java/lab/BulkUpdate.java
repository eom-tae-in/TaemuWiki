package lab;

import jakarta.persistence.*;
import moduta.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 한꺼번에 바꾸는 JPQL이 이미 읽어 둔 엔티티와 번호를 어떻게 지나치는지 봐요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Bike.class) @Import(Sql.class)
public class BulkUpdate {
    public static void main(String[] args) throws Exception {
        Lab.both(BulkUpdate.class, (app, lab) -> {
            var tx = new TransactionTemplate(app.getBean(PlatformTransactionManager.class)); var em = LockModes.SharedEm.of(app);
            var b17 = new Bike.Id("A", "B17");
            tx.executeWithoutResult(s -> {
                var bike = em.find(Bike.class, b17);
                // #region bulk
                em.createQuery("update Bike b set b.state = HELD where b.bikeId = 'B17'")
                        .executeUpdate();
                // #endregion
                Lab.say("벌크 UPDATE 뒤: 손에 든 엔티티 %s·%d, DB %s", bike.state(), bike.version(), lab.bike("B17"));
                Lab.must(bike.state() == Bike.State.AVAILABLE, "엔티티는 옛 값");
                em.clear();
                Lab.say("em.clear() 뒤 다시 읽으면: %s·%d", em.find(Bike.class, b17).state(), em.find(Bike.class, b17).version());
            });
            for (String versioned : new String[]{"", "versioned "}) {
                lab.reset("schema.sql"); Sql.SENT.clear();
                var a = app.getBean(EntityManagerFactory.class).createEntityManager();      // A가 7을 읽어 두고
                a.getTransaction().begin(); var mine = a.find(Bike.class, b17);
                var t = new Thread(() -> tx.executeWithoutResult(s ->                        // 그사이 관리자가 한꺼번에 바꿔요
                        em.createQuery("update " + versioned + "Bike b set b.state = HELD where b.bikeId = 'B17'").executeUpdate()));
                t.start(); t.join(3000);
                String result = Lab.outcome(() -> { mine.hold(); a.getTransaction().commit(); return 0; });
                if (a.getTransaction().isActive()) a.getTransaction().rollback(); a.close();
                Lab.say("%-9s 벌크 뒤 옛 번호 7로 커밋한 A: %-18s DB %s", versioned.isEmpty() ? "보통" : "versioned", result, lab.bike("B17"));
                Lab.must(result.equals("성공") == versioned.isEmpty(), "versioned만 막아야 해요");
            }
        });
    }
}
