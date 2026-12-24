package study.ch11;

import org.junit.jupiter.api.Test;
import study.FeePolicy;

import java.time.*;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 시계를 안에서 꺼내 쓰는 요금 계산이에요. 컴퓨터의 시간대에 따라 답이 달라져요. */
class WallClockTests {
    // #region zone
    static long won(LocalDateTime startedAt, Instant now) {
        LocalDateTime local = LocalDateTime.ofInstant(now, ZoneId.systemDefault());    // 컴퓨터의 시간대
        long over = Duration.between(startedAt.plusMinutes(60), local).toSeconds();
        return FeePolicy.price(Math.max(0, over));
    }

    @Test void 무료가_끝나고_600초면_200원이다() {
        LocalDateTime startedAt = LocalDateTime.parse("2026-05-18T09:00:37");          // 한국 시각
        Instant now = Instant.parse("2026-05-18T01:10:37Z");                           // 한국 10:10:37

        assertEquals(200, won(startedAt, now));
    }
    // #endregion
}
