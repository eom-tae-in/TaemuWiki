package bike.ch21;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.when;

@SpringBootTest @Import(MySqlConfig.class)
class RollbackAndRetryTest {
    @Autowired ApprovalDesk desk;
    @Autowired JdbcClient jdbc;
    @MockitoBean(name = "approvalNumbers") Supplier<String> numbers;

    // #region c06
    @BeforeEach void seed() { Seed.reset(jdbc); }       // 시작할 때 치워요

    @Test void 중간에_죽으면_처음으로_돌아가고_다시_하면_한_건이다() {
        when(numbers.get()).thenThrow(new IllegalStateException("번호 발급 실패"))
                .thenReturn("R1");
        var k1 = new ApproveCommand("A", "U1", "k1", "B17");

        assertThatThrownBy(() -> desk.approve(k1)).hasMessage("번호 발급 실패");
        assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("AVAILABLE 7");       // 되돌아왔어요
        assertThat(Seed.approvals(jdbc)).isZero();

        desk.approve(k1);                               // 같은 요청을 다시 보내요
        assertThat(Seed.bike(jdbc, "A", "B17")).isEqualTo("HELD 8");
        assertThat(Seed.approvals(jdbc)).isEqualTo(1);
    }
    // #endregion
}
