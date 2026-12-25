package ride.rental;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.modulith.test.ApplicationModuleTest;

/** 소비자 계약. 보상이 기대하는 이벤트를 대여가 정말 내보내는지 봐요. 보상은 켜지 않아요. */
@ApplicationModuleTest(verifyAutomatically = false)    // 구조는 따로 봐요
class K5Contract {
    @Autowired ReturnBike returns;
    @Autowired PendingReturns pending;
    @Autowired @Qualifier("rentalDb") DataSource db;
    //#region contract
    @Test
    void rewardsGetsWhatItAskedFor() {
        new JdbcTemplate(db).update("INSERT INTO rental"
                + "(tenant,rental_id,rider,bike) VALUES('A','R1','U1','B17')");
        var at = Instant.parse("2026-03-31T14:59:59.999Z");
        returns.close("A", "R1", "E1", at);
        // 보상이 적어 준 기대: 이용자는 U1, 시각은 반납한 때
        var sent = pending.find("A", "E1").orElseThrow();
        assertEquals("U1", sent.rider());
        assertEquals(at, sent.returnedAt());
        assertEquals("R1", sent.rentalId());
    }
    //#endregion
}
