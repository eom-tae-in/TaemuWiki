package proof;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import ride.rental.*;
import ride.rental.DeviceReports.Outcome;
import ride.rental.Rides.State;
import ride.rental.domain.Rental;

class RentalRulesTest {
    static final Instant T0 = Instant.parse("2026-03-31T14:00:00Z");
    static Rental asked() { return new Rental("A", "R1", "U1", "B17", "K1", "C1", State.UNLOCKING, T0, null, null); }

    @Test void 늦게_온_성공도_타는_중이_돼요() { assertEquals(State.RIDING, asked().with(State.UNKNOWN).deviceSaid(Outcome.UNLOCKED).state()); }
    @Test void 같은_시각으로_또_반납하면_그대로예요() { var done = asked().with(State.RIDING).close(T0.plusSeconds(60), "S1", T0.plusSeconds(60)); assertEquals(done, done.close(T0.plusSeconds(60), "S1", T0.plusSeconds(90))); }
    @Test void 다른_시각으로_또_반납하면_거절해요() { var done = asked().with(State.RIDING).close(T0.plusSeconds(60), "S1", T0.plusSeconds(60)); assertThrows(Refused.class, () -> done.close(T0.plusSeconds(61), "S1", T0.plusSeconds(90))); }
    @Test void 모르던_대여소는_채우고_아는_대여소는_안_바꿔요() { var done = asked().with(State.RIDING).close(T0, null, T0).foundAt("S1"); assertEquals("S1", done.station()); assertThrows(Refused.class, () -> done.foundAt("S2")); }
    @Test void 시작보다_이른_시각은_받지_않아요() { assertThrows(Refused.class, () -> asked().with(State.RIDING).close(T0.minusMillis(1), "S1", T0)); }
}
