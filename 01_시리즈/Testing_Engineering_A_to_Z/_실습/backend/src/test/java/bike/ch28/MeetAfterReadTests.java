package bike.ch28;

import bike.*;
import bike.approval.*;
import bike.race.*;
import broken.ch28.UncheckedDesk;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import static org.junit.jupiter.api.Assertions.*;

/** C03. {@code -Ddesk=unchecked}면 바꿀 때 확인하지 않는 결함으로 바꿔요. */
@SpringBootTest @Import({MySqlConfig.class, Meeting.Config.class, UncheckedDesk.class})
class MeetAfterReadTests {
    @Autowired ApprovalDesk right;
    @Autowired UncheckedDesk wrong;
    @Autowired JdbcClient jdbc;

    Approval approve(String rider, String key) {
        var c = new ApproveCommand("A", rider, key, "B17");
        return "unchecked".equals(System.getProperty("desk")) ? wrong.approve(c) : right.approve(c);
    }

    @BeforeEach void seed() { Seed.reset(jdbc); }
    @AfterEach void open() { Meeting.none(); }

    // #region c03
    @RepeatedTest(5) void 둘_다_비었다고_읽어도_한_명만_빌린다() throws Exception {
        Meeting.bothAfter("findById");

        var told = Two.run(() -> approve("U1", "k1"), () -> approve("U2", "k2"));

        assertAll(told.toString(),
                () -> assertEquals(1, Two.count(told, "승인"), "승인"),
                () -> assertEquals(1, Two.count(told, "거절 BIKE_UNAVAILABLE"), "거절"),
                () -> assertEquals("HELD 8", Seed.bike(jdbc, "A", "B17")),
                () -> assertEquals(1, Seed.approvals(jdbc), "저장된 승인"));
    }
    // #endregion
}
