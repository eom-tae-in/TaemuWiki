package proof;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ride.rewards.domain.ReturnPolicy;

/** 단가의 경계만 봐요. 스프링도 DB도 필요 없어요. */
class PolicyTest {
    @ParameterizedTest @CsvSource({"2026-03-31T14:59:59.999Z,v1,200", "2026-03-31T15:00:00Z,v2,300"})
    void 잠근_시각이_정책을_골라요(Instant lockedAt, String policy, int points) {
        assertEquals(new ReturnPolicy.Quote(policy, points), new ReturnPolicy().quote(lockedAt));
    }
}
