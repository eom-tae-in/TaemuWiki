package study.http;

import study.unlock.Result;

import java.time.Duration;
import java.util.function.Function;

/** 여는 명령은 다시 보내지 않고, 결과를 묻는 일만 다시 해요. */
public class PatientLookup {
    /** 시간을 밖에서 받아요. 테스트는 기다리지 않고 시계만 돌려요. */
    public interface Time { long millis(); void sleep(long millis); }

    private final Time time;
    public PatientLookup(Time time) { this.time = time; }

    // #region ask
    /** 많아야 tries번, 모두 합쳐 total 안에서만 물어요. */
    public Result ask(Function<Duration, Result> lookup,
                      int tries, long pause, long total) {
        long end = time.millis() + total;
        for (int i = 1; i <= tries; i++) {
            long left = end - time.millis();
            if (left <= 0) break;
            Result told = lookup.apply(Duration.ofMillis(left));
            if (told == Result.OPENED) return told;
            long rest = Math.min(pause << (i - 1), end - time.millis());  // 100, 200, 400…
            if (i < tries && rest > 0) time.sleep(rest);
        }
        return Result.PENDING;          // 시간을 다 썼어요. 실패가 아니라 모름이에요
    }
    // #endregion
}
