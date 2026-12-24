package bike.ch21;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.transaction.*;
import org.springframework.transaction.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static java.time.Duration.ofSeconds;
import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;

/** 되돌린다고 믿은 테스트 뒤에 무엇이 남는지 세요. */
@SpringBootTest @Import(MySqlConfig.class)
@Transactional
class LeftoverTests {
    @Autowired ApprovalAttempt attempt;
    @Autowired AttemptLog log;
    @Autowired JdbcClient jdbc;
    @Autowired PlatformTransactionManager manager;
    final ApproveCommand k1 = new ApproveCommand("A", "U1", "k1", "B17");

    @BeforeTransaction void seed() { Seed.reset(jdbc); }

    // #region count
    @AfterTransaction void 남은_것(TestInfo t) {
        int logs = jdbc.sql("SELECT COUNT(*) FROM attempt_log").query(Integer.class).single();
        System.out.printf("  %s: 승인 %d건, 시도 기록 %d건이 남음%n",
                t.getDisplayName(), Seed.approvals(jdbc), logs);
    }
    // #endregion

    // #region three
    @Test void 그냥_승인한다() { attempt.tryOnce(k1); }

    @Test void 따로_커밋하는_기록을_남긴다() {
        attempt.tryOnce(k1);
        log.write(k1, "OK");                            // REQUIRES_NEW
    }
    @Test void 기다리다_끊는_시간_제한을_쓴다() {
        assertTimeoutPreemptively(ofSeconds(5), () -> { attempt.tryOnce(k1); });
    }
    @Test void 끝까지_기다리는_시간_제한을_쓴다() {
        assertTimeout(ofSeconds(5), () -> { attempt.tryOnce(k1); });
    }
    // #endregion

    // #region wait
    @Test void 새_트랜잭션이_같은_줄을_기다린다() {
        attempt.tryOnce(k1);                            // 테스트의 트랜잭션이 B17을 잠갔어요
        var fresh = new TransactionTemplate(manager);
        fresh.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> fresh.execute(tx -> {
            jdbc.sql("SET innodb_lock_wait_timeout = 1").update();      // 기본은 50초예요
            return jdbc.sql("UPDATE bike SET version_no = 9 WHERE bike_id = 'B17'").update();
        })).isInstanceOf(CannotAcquireLockException.class);
    }
    // #endregion
}
