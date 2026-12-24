package bike.ch21;

import bike.*;
import bike.approval.*;
import bike.unlock.UnlockPort;
import broken.ch21.EagerRequester;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.transaction.*;
import org.springframework.transaction.annotation.Transactional;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 문을 여는 두 구현을 되돌리는 테스트와 커밋하는 테스트로 시험해요. */
class OpenDoorTests {
    static final ApproveCommand K1 = new ApproveCommand("A", "U1", "k1", "B17");

    @SpringBootTest @Import(MySqlConfig.class)
    static abstract class Same {
        @Autowired ApprovalDesk desk;
        @Autowired JdbcClient jdbc;
        @MockitoBean UnlockPort lock;
        @MockitoBean(name = "approvalNumbers") Supplier<String> numbers;

        @BeforeTransaction void seedOutside() { Seed.reset(jdbc); }     // 되돌리는 테스트는 트랜잭션 밖에서 치워요
        @BeforeEach void seed() {
            if (!TestTransaction.isActive()) Seed.reset(jdbc);
            when(numbers.get()).thenReturn("R1");
        }

        // #region opens
        void opens() {
            desk.approve(K1);
            verify(lock).send("R1", "B17");
        }
        // #endregion
    }
    @Nested class 커밋을_기다리는_코드 {
        // #region two
        @Nested @Transactional class 되돌리는_테스트 extends Same {
            @Test void 승인하면_문을_연다() { opens(); }
        }
        @Nested class 커밋하는_테스트 extends Same {
            @Test void 승인하면_문을_연다() { opens(); }
            @Test void 커밋이_실패하면_문을_열지_않는다() { commitFails(this); }
        }
        // #endregion
    }
    @Nested class 기다리지_않는_결함 {
        @Nested @Import(EagerRequester.Instead.class)
        @Transactional class 되돌리는_테스트 extends Same {
            @Test void 승인하면_문을_연다() { opens(); }
        }
        @Nested @Import(EagerRequester.Instead.class)
        class 커밋하는_테스트 extends Same {
            @Test void 승인하면_문을_연다() { opens(); }
            @Test void 커밋이_실패하면_문을_열지_않는다() { commitFails(this); }
        }
    }

    // #region fails
    /** 승인 번호가 이미 있어서 커밋할 때 INSERT가 거절돼요. */
    static void commitFails(Same t) {
        t.jdbc.sql("INSERT INTO approval VALUES ('A','R1','U2','APPROVE','k9','B18',5)").update();

        assertThatThrownBy(() -> t.desk.approve(K1)).isInstanceOf(Refused.class);

        assertThat(Seed.bike(t.jdbc, "A", "B17")).isEqualTo("AVAILABLE 7");
        verify(t.lock, never()).send(any(), any());     // 승인이 없으니 문도 그대로여야 해요
    }
    // #endregion
}
