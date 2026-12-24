package bike.ch18;

import bike.*;
import bike.unlock.UnlockPort;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@SpringBootTest @AutoConfigureMockMvc @Import(MySqlConfig.class)
class RefusedLeavesNothingTest {
    @Autowired MockMvcTester mvc;
    @Autowired JdbcClient jdbc;
    @MockitoBean UnlockPort lock;
    @BeforeEach void seed() { Seed.reset(jdbc); }

    // #region c05
    @Test void 다른_지역은_거절하고_아무것도_남기지_않는다() {
        var result = Ask.approval(mvc, "B", "test-U1");

        assertThat(result).hasStatus(403)
                .bodyText().isEqualTo("{\"code\":\"WRONG_TENANT\"}");       // 이것 말고는 없어요
        assertThat(Seed.bike(jdbc, "B", "B17")).isEqualTo("AVAILABLE 7");
        assertThat(Seed.approvals(jdbc)).isZero();
        verifyNoInteractions(lock);                                       // 자물쇠 명령 없음
    }
    // #endregion
}
