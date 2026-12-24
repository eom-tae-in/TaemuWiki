package bike.ch28;

import bike.*;
import bike.approval.*;
import bike.race.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** 연결이 하나뿐이면 두 작업자가 만날 수 없어요. 결과를 버리는 테스트는 그것도 몰라요. */
@SpringBootTest(properties = {"spring.datasource.hikari.maximum-pool-size=1", "spring.datasource.hikari.connection-timeout=1000"})
@Import({MySqlConfig.class, Meeting.Config.class})
class PoolTests {
    @Autowired ApprovalDesk desk;
    @Autowired JdbcClient jdbc;
    @BeforeEach void seed() { Meeting.none(); Seed.reset(jdbc); Meeting.bothAfter("findById"); }
    Approval ask(String rider, String key) { return desk.approve(new ApproveCommand("A", rider, key, "B17")); }

    // #region ignore
    @Test void 결과를_버리는_테스트() {
        try (var workers = Executors.newFixedThreadPool(2)) {
            workers.submit(() -> ask("U1", "k1"));          // 결함: 돌려받은 Future를 버려요
            workers.submit(() -> ask("U2", "k2"));
        }
        assertTrue(Seed.approvals(jdbc) <= 1, "두 명이 빌렸어요");
    }
    // #endregion
    // #region collect
    @Test void 결과를_모두_모으는_테스트() throws Exception {
        var told = Two.run(() -> ask("U1", "k1"), () -> ask("U2", "k2"));
        assertEquals(1, Two.count(told, "승인"), told.toString());
    }
    // #endregion
}
