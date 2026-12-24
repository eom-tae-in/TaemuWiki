package bike.ch19;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.transaction.*;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.annotation.Transactional;

/** @Transactional 테스트가 끝난 뒤 데이터가 남았는지 봐요. */
class WhoRollsBackTests {
    static abstract class SameTest {
        @Autowired RestTestClient client;
        @Autowired JdbcClient jdbc;

        @BeforeTransaction void seed() { Seed.reset(jdbc); }
        // #region tx
        @Test @Transactional void 승인을_한_번_요청한다() {
            Ask.approval(client, "A", "k1").expectStatus().isCreated();
        }
        @AfterTransaction void 끝난_뒤에_남은_것() {
            String where = getClass().getSimpleName();
            System.out.println("  " + where + ": 끝난 뒤 승인 " + Seed.approvals(jdbc) + "건");
            Seed.reset(jdbc);
        }
        // #endregion
    }

    @Nested @SpringBootTest @AutoConfigureMockMvc @AutoConfigureRestTestClient @Import(MySqlConfig.class)
    class 가짜_서블릿 extends SameTest {}

    @Nested @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT) @AutoConfigureRestTestClient @Import(MySqlConfig.class)
    class 실제_포트 extends SameTest {}
}
