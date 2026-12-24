package ch19;

import java.util.*;

/** 파티션 하나의 미완료 목록. 받은 순서대로 적어 두고, 앞에서부터 이어서 끝난 데까지만 저장해도 된다고 답해요. */
// #region tracker
public class Tracker {
    private final Deque<Long> waiting = new ArrayDeque<>();   // 받은 번호를 받은 순서대로
    private final Set<Long> done = new HashSet<>();           // 끝났지만 앞이 막힌 번호
    private long next = -1;                                   // 저장해도 되는 다음 위치

    public void received(long offset) {
        if (waiting.isEmpty() && next < 0) next = offset;
        waiting.add(offset);
    }

    public long finished(long offset) {
        done.add(offset);
        while (!waiting.isEmpty() && done.remove(waiting.peek()))
            next = waiting.poll() + 1;                        // 맨 앞이 끝났을 때만 나아가요
        return next;
    }

    public long next() { return next; }
    public int open() { return waiting.size(); }
}
// #endregion
