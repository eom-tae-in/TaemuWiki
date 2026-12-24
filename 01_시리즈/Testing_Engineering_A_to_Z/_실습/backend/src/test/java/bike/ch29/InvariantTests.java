package bike.ch29;

import bike.*;
import bike.approval.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 저장된 것끼리 맞는지 보는 쿼리. 일부러 틀린 데이터로 쿼리부터 시험해요. */
@SpringBootTest @Import(MySqlConfig.class)
class InvariantTests {
    @Autowired ApprovalDesk desk;
    @Autowired JdbcClient jdbc;
    @BeforeEach void seed() { Seed.reset(jdbc); }

    // #region query
    /** 지금 빌려 간 자전거에는 그 버전의 승인이 꼭 하나 있어야 해요. */
    static final String BROKEN = """
            SELECT CONCAT(b.tenant_id, ' ', b.bike_id, ' ', b.version_no,
                          ' 승인 ', COUNT(a.approval_id))
            FROM bike b LEFT JOIN approval a
              ON a.tenant_id = b.tenant_id AND a.bike_id = b.bike_id
             AND a.held_version = b.version_no
            WHERE b.bike_state = 'HELD'
            GROUP BY b.tenant_id, b.bike_id, b.version_no
            HAVING COUNT(a.approval_id) <> 1""";
    // #endregion
    List<String> broken() { return jdbc.sql(BROKEN).query(String.class).list(); }

    // #region tests
    @Test void 정상이면_아무것도_없다() {
        desk.approve(new ApproveCommand("A", "U1", "k1", "B17"));
        assertEquals(List.of(), broken());
    }
    @Test void 승인_없이_잡힌_자전거를_정확히_찾는다() {
        jdbc.sql("""
                UPDATE bike SET bike_state = 'HELD', version_no = 8
                WHERE tenant_id = 'A' AND bike_id = 'B17'""").update();
        assertEquals(List.of("A B17 8 승인 0"), broken());
    }
    @Test void 모두_거절하는_코드도_이_쿼리는_통과한다() {
        assertEquals(List.of(), broken());              // 아무것도 하지 않았어요
        assertEquals(0, Seed.approvals(jdbc));
    }
    // #endregion
}
