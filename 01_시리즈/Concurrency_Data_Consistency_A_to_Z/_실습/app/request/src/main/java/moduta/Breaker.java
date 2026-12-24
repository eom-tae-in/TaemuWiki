package moduta;

/** 회로 차단기: 연달아 실패하면 잠시 부르지 않고, 시간이 지나면 하나만 보내 봐요. */
// #region breaker
class Breaker {
    enum State { CLOSED, OPEN, HALF_OPEN }
    private final int limit; private final long openNanos;
    private State state = State.CLOSED;
    private int failures; private long openedAt;
    Breaker(int limit, long openMillis) {
        this.limit = limit; openNanos = openMillis * 1_000_000;
    }

    /** 지금 불러도 되나요? */
    synchronized boolean allow() {
        if (state == State.OPEN && System.nanoTime() - openedAt >= openNanos) {
            state = State.HALF_OPEN;
            return true;                              // 이 요청 하나로 시험해요
        }
        return state == State.CLOSED;
    }
    synchronized void succeeded() { state = State.CLOSED; failures = 0; }
    synchronized void failed() {
        if (state == State.HALF_OPEN || ++failures >= limit) {
            state = State.OPEN; openedAt = System.nanoTime(); failures = 0;
        }
    }
    synchronized State state() { return state; }
}
// #endregion
