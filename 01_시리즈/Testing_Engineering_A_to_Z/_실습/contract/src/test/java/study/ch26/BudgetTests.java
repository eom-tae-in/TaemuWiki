package study.ch26;

import org.junit.jupiter.api.Test;
import study.http.PatientLookup;
import study.unlock.Result;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 조회 한 번이 300ms씩 답이 없을 때 얼마나 묻고 언제 포기하는지 봐요. 시계는 가짜예요. */
class BudgetTests {
    // #region time
    static class FakeTime implements PatientLookup.Time {
        long now;
        public long millis() { return now; }
        public void sleep(long millis) { now += millis; }
    }
    // #endregion
    final FakeTime time = new FakeTime();
    final List<Long> askedAt = new ArrayList<>();

    // #region budget
    @Test void 모두_합쳐_1초_안에_포기한다() {
        var lookup = new PatientLookup(time);

        Result r = lookup.ask(left -> {
            askedAt.add(time.now);
            time.now += Math.min(300, left.toMillis());             // 답 없이 시간만 가요
            return Result.PENDING;
        }, 5, 100, 1_000);

        assertEquals(Result.PENDING, r);
        assertEquals(List.of(0L, 400L, 900L), askedAt);             // 물은 때
        assertEquals(1_000, time.now, "포기한 때");
    }
    // #endregion

    // #region naive
    /** 결함: 횟수만 세고 전체 시간은 보지 않아요. */
    @Test void 횟수만_세면() {
        for (int i = 1; i <= 5; i++) {
            askedAt.add(time.now);
            time.now += 300;
            if (i < 5) time.sleep(100L << (i - 1));
        }
        assertTrue(time.now <= 1_000, "포기한 때 " + time.now + "ms, 물은 때 " + askedAt);
    }
    // #endregion

    // #region layers
    @Test void 층마다_세_번씩_다시_하면() {
        int[] arrived = {0};
        Runnable server = () -> { arrived[0]++; throw new IllegalStateException("답 없음"); };
        Runnable client = again(server), service = again(client), gateway = again(service);

        assertThrows(IllegalStateException.class, gateway::run);
        assertEquals(27, arrived[0]);                               // 3 × 3 × 3
    }
    static Runnable again(Runnable inner) {
        return () -> {
            for (int i = 1; ; i++) try { inner.run(); return; }
                catch (IllegalStateException e) { if (i == 3) throw e; }
        };
    }
    // #endregion
}
