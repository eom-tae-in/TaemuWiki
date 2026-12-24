package bike.ride;

import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.Resource;
import org.springframework.jdbc.core.simple.JdbcClient;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static bike.ride.RideTest.Data.*;
import static bike.ride.RideTest.Times.at;
import static org.junit.jupiter.api.Assertions.*;

/** 이미 잘못 적힌 원장을 찾는 점검. 점검도 맞는 자료와 틀린 자료로 시험해요. */
@SpringBootTest @RideTest
class AuditTests {
    @Autowired FeeDesk fees;
    @Autowired ReturnDesk returns;
    @Autowired RideTest.Hands clock;
    @Autowired JdbcClient jdbc;
    @Value("classpath:fee_audit.sql") Resource sql;

    @BeforeEach void seed() { riding(jdbc); clock.set("10:30:00"); }

    List<String> odd() throws Exception {
        return jdbc.sql(sql.getContentAsString(StandardCharsets.UTF_8)).query((r, i) -> "%s/%s 받을 구간 %d, 적힌 줄 %d, 보정 %d".formatted(r.getString(1), r.getString(2), r.getInt(3), r.getInt(4), r.getInt(6))).list();
    }

    // #region right
    @Test void 맞는_원장은_나오지_않는다() throws Exception {
        returns.giveBack("A", "R1", at("10:10:37"));        // 정확히 600초
        fees.settle("B", "R1", at("10:29:00"));             // 3구간을 먼저 적고
        returns.giveBack("B", "R1", at("10:10:37"));        // 늦게 온 반납이 둘을 돌려줘요

        assertEquals(List.of(), odd());
    }
    // #endregion
    // #region wrong
    @Test void 더_받은_대여와_덜_받은_대여를_찾는다() throws Exception {
        returns.giveBack("A", "R1", at("10:10:37"));
        returns.giveBack("B", "R1", at("10:15:37"));
        jdbc.sql("INSERT INTO fee_charge VALUES ('A','R1','2026-05',2,200)").update();
        jdbc.sql("DELETE FROM fee_charge"
                + " WHERE tenant_id = 'B' AND block_no = 1").update();

        assertEquals(List.of("A/R1 받을 구간 1, 적힌 줄 2, 보정 0",
                "B/R1 받을 구간 2, 적힌 줄 1, 보정 0"), odd());
    }
    // #endregion
    // #region repair
    @Test void 고친_코드로_다시_정산하면_더_받은_만큼_돌려준다() throws Exception {
        returns.giveBack("A", "R1", at("10:10:37"));
        jdbc.sql("INSERT INTO fee_charge VALUES ('A','R1','2026-05',2,200)").update();

        fees.settle("A", "R1", at("10:30:00"));

        assertEquals("1:200 2:200", rows(jdbc, "fee_charge", "A"));   // 틀린 기록도 남겨요
        assertEquals("2:-200", rows(jdbc, "fee_correction", "A"));
        assertEquals(List.of(), odd());
    }
    // #endregion
}
