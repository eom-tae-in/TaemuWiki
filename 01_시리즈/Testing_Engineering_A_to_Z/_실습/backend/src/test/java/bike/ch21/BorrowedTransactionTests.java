package bike.ch21;

import bike.*;
import bike.approval.*;
import broken.ch21.SelfCallingDesk;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.transaction.BeforeTransaction;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** 트랜잭션이 켜지지 않는 결함을 두 테스트가 만나요. */
class BorrowedTransactionTests {
    @SpringBootTest @Import({MySqlConfig.class, SelfCallingDesk.class})
    static abstract class Same {
        @Autowired SelfCallingDesk desk;
        @Autowired JdbcClient jdbc;
        @BeforeTransaction @BeforeEach void seed() { Seed.reset(jdbc); }

        // #region same
        void holds() {
            desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
            assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("HELD 8");
        }
        // #endregion
    }
    // #region two
    @Nested @Transactional class 되돌리는_테스트 extends Same {
        @Test void 승인하면_자전거를_잡는다() { holds(); }
    }
    @Nested class 커밋하는_테스트 extends Same {
        @Test void 승인하면_자전거를_잡는다() { holds(); }
    }
    // #endregion
}
