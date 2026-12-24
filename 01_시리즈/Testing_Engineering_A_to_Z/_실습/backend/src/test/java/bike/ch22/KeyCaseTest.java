package bike.ch22;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @Import(MySqlConfig.class)
class KeyCaseTest {
    @Autowired ApprovalDesk desk;
    @Autowired JdbcClient jdbc;
    @BeforeEach void seed() { Seed.reset(jdbc); }

    // #region test
    @Test void 대문자만_다른_키는_다른_요청이다() {
        Approval lower = desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
        Approval upper = desk.approve(new ApproveCommand("A", "U1", "K1", "B18"));

        assertThat(upper.number()).isNotEqualTo(lower.number());
        assertThat(Seed.bike(jdbc, "A", "B18")).isEqualTo("HELD 8");
    }
    // #endregion
}
