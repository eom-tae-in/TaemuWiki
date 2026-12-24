package bike.ch19;

import bike.*;
import bike.unlock.UnlockPort;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient
@Import(MySqlConfig.class)
class RealHttpTest {
    @Autowired RestTestClient client;
    @Autowired JdbcClient jdbc;
    @MockitoBean UnlockPort lock;

    // #region c01
    @BeforeEach void seed() { Seed.reset(jdbc); }              // 치우는 일은 테스트의 책임이에요

    @Test void 승인하면_자전거_한_대만_잡히고_명령이_한_번_나간다() {
        String body = Ask.approval(client, "A", "k1").expectStatus().isCreated()
                .expectBody(String.class).returnResult().getResponseBody();

        String id = jdbc.sql("SELECT approval_id FROM approval")
                .query(String.class).single();                 // 한 건이 아니면 여기서 실패해요
        assertEquals(Json.held(id), body);                     // 저장된 번호를 응답했어요
        assertEquals("HELD 8", Seed.bike(jdbc, "A", "B17"));
        assertEquals("AVAILABLE 7", Seed.bike(jdbc, "A", "B18"));
        assertEquals("AVAILABLE 7", Seed.bike(jdbc, "B", "B17"));
        verify(lock).send(id, "B17");
    }
    // #endregion
}
