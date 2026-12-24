package message.ch31;

import broken.ch31.LatestWins;
import message.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** D03. 9가 8보다 먼저 와요. {@code -Ddesk=latest}면 번호가 큰 것만 받아요. */
@SpringBootTest(classes = MessageApp.class) @Import(Containers.class)
@TestMethodOrder(MethodOrderer.MethodName.class)
class OrderTests {
    @Autowired JdbcClient jdbc;
    @Autowired WalletVersions right;
    @BeforeEach void seed() { Wallet.seed(jdbc); }

    void receive(int version, int delta) {
        if ("latest".equals(System.getProperty("desk"))) new LatestWins(jdbc).receive("U1", version, delta);
        else right.receive("U1", version, delta);
        System.out.printf("  %d번 %+d점을 받은 뒤: %s%n", version, delta, wallet());
    }
    String wallet() { return jdbc.sql("SELECT CONCAT(points, '점, 버전 ', version_no) FROM wallet").query(String.class).single(); }

    // #region d03
    @Test void a_순서가_뒤집혀도_모두_한_번씩_더한다() {
        receive(9, -50);
        assertEquals("1000점, 버전 7", wallet());             // 아직 못 더해요
        assertEquals(Optional.of(8), right.missing("U1"));   // 8을 기다린다고 알려요
        receive(8, +200);
        receive(9, -50);                                     // 9가 한 번 더 왔어요
        assertEquals("1150점, 버전 9", wallet());
        assertEquals(Optional.empty(), right.missing("U1"));
    }
    // #endregion

    // #region never
    @Test void b_8이_끝내_안_오면_원본을_다시_읽는다() {
        var source = Map.of(8, +200, 9, -50);                // 보낸 쪽의 원장
        receive(9, -50);
        int missing = right.missing("U1").orElseThrow();     // 기다리지 않고 물어요
        receive(missing, source.get(missing));
        assertEquals("1150점, 버전 9", wallet());
    }
    // #endregion
}
