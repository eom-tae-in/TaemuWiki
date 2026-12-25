package ch33;

import static kit.Kit.*;

import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 스프링의 이벤트를 듣는 세 가지 때. 보상이 고장 나거나, 반납의 커밋이 실패하면 무엇이 남을까요? */
public class Listeners {
    record Returned(String rentalId) { }
    static boolean rewardBroken, commitBroken, bare;

    @Configuration @EnableTransactionManagement
    static class Base {
        @Bean DataSource db() { var d = new HikariDataSource(); d.setJdbcUrl("jdbc:h2:mem:ch33"); return d; }
        @Bean JdbcTemplate jdbc(DataSource d) { var t = new JdbcTemplate(d); t.execute("CREATE TABLE IF NOT EXISTS rental(id VARCHAR(9) PRIMARY KEY)"); t.execute("CREATE TABLE IF NOT EXISTS ledger(id VARCHAR(9), points INT CHECK (points < 1000))"); return t; }
        @Bean PlatformTransactionManager tx(DataSource d) { return new JdbcTransactionManager(d); }
    }
    public static class Returns {
        final JdbcTemplate db; final ApplicationEventPublisher events;
        public Returns(JdbcTemplate db, ApplicationEventPublisher events) { this.db = db; this.events = events; }
        //#region publish
        @Transactional
        public void close(String id) {
            db.update("INSERT INTO rental VALUES(?)", id);
            events.publishEvent(new Returned(id));
            if (commitBroken) throw new IllegalStateException("커밋 직전 고장");
        }
        //#endregion
        public void noTx(String id) { close(id); }       // 자기 호출이라 트랜잭션이 안 열려요
    }
    static void pay(JdbcTemplate db, Returned e) { db.update("INSERT INTO ledger VALUES(?, ?)", e.rentalId(), rewardBroken ? 9999 : 200); }

    //#region three
    public static class RightAway {                 // 부른 자리에서 바로
        final JdbcTemplate db;
        public RightAway(JdbcTemplate db) { this.db = db; }
        @EventListener
        public void on(Returned e) { pay(db, e); }
    }
    public static class AfterCommit {               // 커밋이 끝난 뒤
        final JdbcTemplate db;
        public AfterCommit(JdbcTemplate db) { this.db = db; }
        @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
        @Transactional(propagation = Propagation.REQUIRES_NEW)
        public void on(Returned e) { pay(db, e); }
    }
    //#endregion

    static String run(Class<?> listener, boolean reward, boolean commit) {
        rewardBroken = reward; commitBroken = commit;
        try (var c = new AnnotationConfigApplicationContext(Base.class, Returns.class, listener)) {
            String got = attempt(() -> { if (bare) c.getBean(Returns.class).noTx("R1"); else c.getBean(Returns.class).close("R1"); return "성공"; }); var db = c.getBean(JdbcTemplate.class);
            return (got.startsWith("실패") ? "오류" : "성공") + ": 반납 " + db.queryForObject("SELECT COUNT(*) FROM rental", Integer.class) + ", 지급 " + db.queryForObject("SELECT COUNT(*) FROM ledger", Integer.class);
        }
    }
    public static void main(String[] args) {
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        int[] w = {28, 26, 26}; var a = RightAway.class; var b = AfterCommit.class;
        row(w, "상황", "부른 자리에서 바로", "커밋이 끝난 뒤");
        row(w, "평소", run(a, false, false), run(b, false, false));
        row(w, "보상이 고장", run(a, true, false), run(b, true, false));
        row(w, "반납의 커밋이 실패", run(a, false, true), run(b, false, true));
        bare = true; row(w, "트랜잭션을 안 열고 발행", run(a, false, false), run(b, false, false));
    }
}
