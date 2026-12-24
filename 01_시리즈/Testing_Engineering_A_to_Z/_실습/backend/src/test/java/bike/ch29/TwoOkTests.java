package bike.ch29;

import bike.*;
import bike.approval.*;
import bike.race.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 같은 요청 둘을 겹쳐 보내고 두 가지로 세요. {@code -Ddesk=once}면 졌을 때 다시 보지 않는 결함이에요. */
@SpringBootTest @Import({MySqlConfig.class, Meeting.Config.class})
class TwoOkTests {
    @Autowired ApprovalDesk desk;
    @Autowired ApprovalAttempt attempt;
    @Autowired JdbcClient jdbc;
    final ApproveCommand k1 = new ApproveCommand("A", "U1", "k1", "B17");

    // #region once
    Approval approve(ApproveCommand c) {
        if (!"once".equals(System.getProperty("desk"))) return desk.approve(c);
        return attempt.tryOnce(c);                  // 결함: 져도 다시 보지 않아요
    }
    // #endregion

    @BeforeEach void seed() { Seed.reset(jdbc); Meeting.bothAfter("findById"); }
    @AfterEach void open() { Meeting.none(); }

    // #region count
    @Test void 성공한_답의_수를_센다() throws Exception {
        var told = Two.run(() -> approve(k1), () -> approve(k1));
        assertEquals(1, Two.count(told, "승인"), told.toString());
    }
    @Test void 서로_다른_승인의_수를_센다() throws Exception {
        var told = Two.run(() -> approve(k1), () -> approve(k1));
        assertEquals(2, Two.count(told, "승인"), told.toString());      // 둘 다 답을 받고
        assertEquals(1, Set.copyOf(told).size(), told.toString());      // 같은 승인이에요
        assertEquals(1, Seed.approvals(jdbc));
    }
    // #endregion
}
