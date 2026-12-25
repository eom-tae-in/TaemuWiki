package ch26;

import static kit.Kit.*;

import javax.sql.DataSource;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.DefaultTransactionStatus;

/** DB가 둘일 때 @Transactional 하나가 무엇을 묶는지. 관리자가 커밋하고 되돌릴 때마다 한 줄 적어요. */
public class TwoCommits {
    //#region manager
    /** 커밋과 되돌리기를 화면에 적는 관리자. 하는 일은 그대로예요. */
    static class Logged extends DataSourceTransactionManager {
        final String name;
        Logged(String name, DataSource ds) { super(ds); this.name = name; }

        @Override protected void doCommit(DefaultTransactionStatus s) {
            super.doCommit(s); say("  %s DB 커밋", name);
        }
        @Override protected void doRollback(DefaultTransactionStatus s) {
            super.doRollback(s); say("  %s DB 되돌림", name);
        }
    }
    //#endregion
    @Configuration @EnableTransactionManagement static class Two {
        @Bean @Primary DataSource rentalDb() { return make("rental26"); }
        @Bean DataSource rewardDb() { return make("reward26"); }
        @Bean @Primary Logged rentalTx(DataSource rentalDb) { return new Logged("대여", rentalDb); }
        @Bean Logged rewardTx() { return new Logged("보상", rewardDb()); }
        static DataSource make(String n) { var d = new DriverManagerDataSource("jdbc:h2:mem:" + n + ";DB_CLOSE_DELAY=-1"); new JdbcTemplate(d).execute("CREATE TABLE IF NOT EXISTS note(who VARCHAR(20))"); return d; }
    }
    public static class Both {
        final JdbcTemplate rental, reward; private final Rewards rewards;
        public Both(@org.springframework.beans.factory.annotation.Qualifier("rentalDb") DataSource a, @org.springframework.beans.factory.annotation.Qualifier("rewardDb") DataSource b, Rewards rewards) { rental = new JdbcTemplate(a); reward = new JdbcTemplate(b); this.rewards = rewards; }
        //#region both
        @Transactional("rentalTx")
        public void close(boolean crash) {
            rental.update("INSERT INTO note VALUES('반납')");
            rewards.post(reward);
            if (crash) throw new IllegalStateException("마지막에 고장");
        }
        //#endregion
    }
    public static class Rewards {
        //#region rewards
        @Transactional("rewardTx")
        public void post(JdbcTemplate reward) {
            reward.update("INSERT INTO note VALUES('200점')");
        }
        //#endregion
    }
    public static void main(String[] args) {
        ((ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger("ROOT")).setLevel(ch.qos.logback.classic.Level.OFF);
        try (var c = new AnnotationConfigApplicationContext(Two.class, Rewards.class, Both.class)) {
            var both = c.getBean(Both.class); var a = new JdbcTemplate(c.getBean("rentalDb", DataSource.class)); var b = new JdbcTemplate(c.getBean("rewardDb", DataSource.class));
            for (boolean crash : new boolean[]{false, true}) {
                say(crash ? "[마지막에 고장]" : "[아무 일 없음]");
                try { both.close(crash); } catch (IllegalStateException e) { say("  오류: %s", e.getMessage()); }
                say("  남은 것: 반납 %d건, 지급 %d건", Lab.left(a), Lab.left(b));
            }
        }
    }
}
