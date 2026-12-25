package proof;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ride.rewards.domain.ReturnPolicy;
import ride.rewards.domain.ReturnPolicy.*;

/** 단가의 경계와 대여소 조건만 봐요. 스프링도 DB도 필요 없어요. */
class PolicyTest {
    @ParameterizedTest @CsvSource({"2026-03-31T14:59:59.999Z,,v1,200", "2026-03-31T15:00:00Z,S2,v2,350", "2026-04-30T14:59:59.999Z,,v2,350", "2026-04-30T15:00:00Z,S1,v3,350"})
    void 받는_반납(Instant lockedAt, String station, String policy, int points) { assertEquals(new Pay(policy, points), new ReturnPolicy().decide("A", lockedAt, station)); }
    @ParameterizedTest @CsvSource({"S2", "S9"})
    void 오월의_다른_대여소는_대상_외(String station) { assertEquals(new NotEligible("v3"), new ReturnPolicy().decide("A", Instant.parse("2026-04-30T15:00:00Z"), station)); }
    @ParameterizedTest @CsvSource({"2026-04-30T15:00:00Z", "2026-05-31T00:00:00Z"})
    void 오월에_대여소를_모르면_정하지_않아요(Instant lockedAt) { assertEquals(new NeedsStation("v3"), new ReturnPolicy().decide("A", lockedAt, null)); }
}
