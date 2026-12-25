package kinds;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import ride.RideApp;
import ride.delivery.Relay;
import ride.rental.PendingReturns;
import ride.rental.ReturnBike;

/** 끝까지. 반납에서 잔액까지 한 줄기와, 가운데가 멈췄을 때 하나만 봐요. */
@SpringBootTest(classes = RideApp.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class K7EndToEnd {
    static final Instant MARCH = Instant.parse("2026-03-31T14:59:59.999Z");
    @Autowired ReturnBike returns; @Autowired Relay relay; @Autowired PendingReturns pending;
    @Autowired @Qualifier("rentalDb") DataSource rentals; @Autowired @Qualifier("rewardDb") DataSource rewards;
    void ride(String id) { new JdbcTemplate(rentals).update("INSERT INTO rental(tenant,rental_id,rider,bike) VALUES('A',?,'U1','B17')", id); }
    //#region end
    @Test
    void aReturnBecomesPoints() {
        ride("R1");
        returns.close("A", "R1", "E1", MARCH);
        relay.deliver("A", "E1");
        assertEquals(200, new JdbcTemplate(rewards).queryForObject(
                "SELECT SUM(points) FROM reward_ledger WHERE rider = 'U1'",
                Integer.class));
    }
    @Test
    void aBrokenRewardLeavesTheWorkWaiting() {
        ride("R2");
        returns.close("A", "R2", "E2", MARCH);
        var broken = new Relay(pending, e -> { throw new RuntimeException(); });
        assertThrows(RuntimeException.class, () -> broken.deliver("A", "E2"));
        assertTrue(pending.find("A", "E2").isPresent());
    }
    //#endregion
}
