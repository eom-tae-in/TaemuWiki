package lab;

import jakarta.persistence.*;
import moduta.*;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.annotation.*;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** @Version이 붙은 자전거를 옛 번호로 바꾸면 어디에서, 어떤 예외가 나오는지 봐요. */
@Configuration @EnableAutoConfiguration @EntityScan(basePackageClasses = Bike.class) @EnableJpaRepositories(basePackageClasses = Bikes.class) @Import({VersionCheck.Rental.class, Sql.class})
public class VersionCheck {
    static Lab lab; static String inside;
    @Service
    static class Rental {
        @PersistenceContext EntityManager em;
        final Bikes bikes;
        Rental(Bikes bikes) { this.bikes = bikes; }
        @Transactional
        void hold(String flush) {
            inside = "메서드 안에서는 아무 일 없음";
            var bike = em.find(Bike.class, new Bike.Id("A", "B17"));
            other();                                   // 그사이 남이 8로 바꾸고 커밋
            try {
                bike.hold();
                if (flush.equals("em.flush()")) em.flush();
                if (flush.equals("repository.flush()")) bikes.flush();
            } catch (RuntimeException e) { inside = "메서드 안에서 " + e.getClass().getSimpleName(); throw e; }
        }
    }
    /** 다른 연결에서 바꾸고 바로 커밋해요. */
    static void other() {
        var t = new Thread(() -> lab.jdbc.sql("UPDATE bike SET version_no = 8 WHERE tenant_id = 'A' AND bike_id = 'B17'").update());
        t.start(); try { t.join(3000); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }
    public static void main(String[] args) throws Exception {
        Lab.both(VersionCheck.class, (app, l) -> {
            lab = l; var r = app.getBean(Rental.class);
            for (String flush : new String[]{"flush 없음", "em.flush()", "repository.flush()"}) {
                lab.reset("schema.sql"); Sql.SENT.clear();
                String caller = Lab.outcome(() -> { r.hold(flush); return 0; });
                if (flush.equals("flush 없음")) Lab.say("보낸 SQL: %s", Sql.last("update"));
                Lab.say("%-20s %-58s 부른 쪽이 받은 것: %s", flush, inside, caller);
                Lab.must(caller.contains("OptimisticLock") && lab.bike("B17").equals("사용 가능·8"), "버전 충돌");
            }
        });
    }
}
