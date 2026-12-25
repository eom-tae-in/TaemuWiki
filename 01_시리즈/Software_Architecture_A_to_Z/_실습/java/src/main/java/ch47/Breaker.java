package ch47;

import java.util.concurrent.Callable;

/** 이해하려고 만든 회로 차단기. 실무에서는 검증된 라이브러리를 써요. */
public class Breaker {
    final int limit; final long restMs; int failures; long openedAt = -1; public long now = -1;
    public Breaker(int limit, long restMs) { this.limit = limit; this.restMs = restMs; }
    long clock() { return now >= 0 ? now : System.currentTimeMillis(); }
    //#region call
    public <T> T call(Callable<T> work, T instead) {
        synchronized (this) {
            if (openedAt >= 0) {
                if (clock() - openedAt < restMs) return instead; // 쉬게 해요
                openedAt = clock();              // 하나만 시험 삼아 보내요
            }
        }
        try {
            T answer = work.call();
            synchronized (this) { failures = 0; openedAt = -1; }
            return answer;
        } catch (Exception e) {
            synchronized (this) {
                if (++failures >= limit) openedAt = clock();
            }
            return instead;
        }
    }
    //#endregion
}
