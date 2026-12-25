package kinds;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import ride.rental.domain.Rental;
import ride.rewards.domain.ReturnPolicy;

/** 순수 도메인. 스프링도 DB도 없어요. 경계값과 규칙의 갈림길을 맡아요. */
class K1Domain {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    //#region domain
    @Test
    void theExactMomentBelongsToTheNewPolicy() {
        var policy = new ReturnPolicy();
        assertEquals(200, policy.quote(CUT.minusMillis(1)).points());
        assertEquals(300, policy.quote(CUT).points());
    }
    //#endregion
    @Test
    void aClosedRentalKeepsItsTime() {
        var closed = new Rental("A", "R1", "U1", "B17", null, null).close("E1", CUT);
        assertSame(closed, closed.close("E2", CUT));
        assertThrows(IllegalStateException.class, () -> closed.close("E3", CUT.plusMillis(1)));
    }
}
