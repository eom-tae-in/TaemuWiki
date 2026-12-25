package first;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/** 첫 판의 최소 인수 조건 여섯. */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:first-test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class FirstTest {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), LATER = Instant.parse("2026-03-31T16:00:00Z");
    @Autowired RideService rides; @Autowired LabClock clock;
    @BeforeEach void reset() { rides.reset(); }

    private RideService.Reward ride(String tenant, Instant lockedAt) { return ride(tenant, lockedAt, null); }
    private RideService.Reward ride(String tenant, Instant lockedAt, String station) {
        rides.rent(tenant, "U1", "K1", "B17"); rides.deviceSaid(tenant, "C1", "UNLOCKED"); clock.set(lockedAt.isAfter(LATER) ? lockedAt : LATER);
        rides.giveBack(tenant, "U1", "R1", lockedAt, station);
        return rides.reward(tenant, "R1");
    }
    @Test void 빌리고_반납하면_포인트를_받아요() { assertEquals("PAID", ride("A", CUT.minusSeconds(60)).status()); }
    @Test void 자정_1밀리초_전은_200점_정각은_350점() { assertEquals(200, ride("A", CUT.minusMillis(1)).points()); clock.set(Instant.parse("2026-03-31T14:00:00Z")); assertEquals(350, ride("B", CUT).points()); }
    @Test void 오월에는_대여소가_지급을_정해요() {
        var may = Instant.parse("2026-05-01T00:00:00Z");
        assertEquals("PAID", ride("A", may, "S1").status()); reset(); assertEquals("NOT_ELIGIBLE", ride("A", may, "S2").status()); reset(); assertEquals("NEEDS_STATION", ride("A", may).status());
        rides.found("A", "R1", "S1", "ops", "카메라 기록"); assertEquals("PAID", rides.reward("A", "R1").status());
    }
    @Test void 같은_반납이_또_와도_한_번만_줘요() { ride("A", CUT); rides.giveBack("A", "U1", "R1", CUT, null); assertEquals(2, rides.items("A", "U1").size()); }
    @Test void 지역이_다르면_같은_번호도_다른_대여예요() { ride("A", CUT); assertThrows(Refused.class, () -> rides.see("B", "U1", "R1")); }
    @Test void 같은_요청_번호로_다른_자전거는_거절해요() { rides.rent("A", "U1", "K1", "B17"); assertEquals("KEY_REUSED", assertThrows(Refused.class, () -> rides.rent("A", "U1", "K1", "B18")).code); }
    @Test void 남의_대여는_없다고_말해요() { ride("A", CUT); assertEquals("NO_RENTAL", assertThrows(Refused.class, () -> rides.see("A", "U2", "R1")).code); }
}
