package study.http;

import java.util.*;

/** 보낸 명령마다 한 줄. 늦게 온 답은 그 명령의 줄에만 적어요. */
public class UnlockBook {
    public enum State { PENDING, OPENED, NEEDS_HUMAN }
    public static class Line {
        public final String command, approval, bike; public final long sentAt; public State state = State.PENDING;
        Line(String command, String approval, String bike, long sentAt) { this.command = command; this.approval = approval; this.bike = bike; this.sentAt = sentAt; }
    }
    private final Map<String, Line> lines = new LinkedHashMap<>();

    // #region book
    public void sent(String command, String approval, String bike, long now) {
        lines.put(command, new Line(command, approval, bike, now));
    }
    /** 늦었더라도 사실이에요. 명령 번호로 제 줄을 찾아 적어요. */
    public void opened(String command) {
        lines.get(command).state = State.OPENED;
    }
    /** 기한이 지나도 모르면 사람에게 넘겨요. 실패로 바꾸지 않아요. */
    public void handOver(long now, long limit) {
        for (Line l : lines.values()) {
            boolean late = now - l.sentAt >= limit;
            if (l.state == State.PENDING && late) l.state = State.NEEDS_HUMAN;
        }
    }
    // #endregion
    public State state(String command) { return lines.get(command).state; }
    public Collection<Line> lines() { return lines.values(); }
}
