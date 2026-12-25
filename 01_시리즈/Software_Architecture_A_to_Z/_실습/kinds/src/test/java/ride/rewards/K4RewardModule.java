package ride.rewards;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;
import ride.rental.RentalReturned;

/** 보상 모듈만 켜요. 스프링 조립과 트랜잭션을 맡아요. */
//#region module
@ApplicationModuleTest(verifyAutomatically = false)    // 구조는 따로 봐요
class K4RewardModule {
    @Autowired Credits credits;
    @Autowired @Qualifier("rewardDb") DataSource db;

    @Test
    void aRejectedNewsLeavesNoReceipt() {
        credits.post(fact("E1", "U1"));
        assertThrows(IllegalStateException.class,
                () -> credits.post(fact("E2", "U9")));      // 이용자가 달라요
        assertEquals(1, new JdbcTemplate(db).queryForObject(
                "SELECT COUNT(*) FROM inbox", Integer.class));
    }
    //#endregion
    static RentalReturned fact(String event, String rider) { return new RentalReturned("A", event, "R1", rider, "B17", Instant.EPOCH); }
}
