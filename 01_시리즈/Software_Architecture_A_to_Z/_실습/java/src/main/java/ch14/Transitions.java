package ch14;

import static kit.Kit.*;

import java.time.Instant;

/** 대여의 상태 전이표를 코드에서 뽑아요. 표와 코드가 어긋날 수 없게요. */
public class Transitions {
    //#region rules
    enum State { ACTIVE, CHECKING, RETURNED }

    /** closedAt은 RETURNED일 때만 있어요. */
    record Rental(State state, Instant startedAt, Instant closedAt) {
        Rental requestReturn() {
            if (state != State.ACTIVE) return this;
            return new Rental(State.CHECKING, startedAt, null);
        }

        /** 장치가 "잠김"을 알려 줬어요. sensedAt은 장치가 잠긴 것을 느낀 시각이에요. */
        Rental lockConfirmed(Instant sensedAt) {
            if (sensedAt.isBefore(startedAt)) return this;       // 지난 대여의 늦은 신호
            if (state != State.RETURNED)
                return new Rental(State.RETURNED, startedAt, sensedAt);
            if (closedAt.equals(sensedAt)) return this;          // 같은 사실이 또 왔어요
            throw new IllegalStateException("이미 다른 시각에 확정됨");
        }

        Rental extend() {
            if (state != State.ACTIVE)
                throw new IllegalStateException("끝났거나 확인 중");
            return this;
        }
    }
    //#endregion

    public static void main(String[] args) {
        var start = Instant.parse("2026-03-31T14:30:00Z"); var at = Instant.parse("2026-03-31T14:59:59.999Z");
        var states = new Rental[]{new Rental(State.ACTIVE, start, null), new Rental(State.CHECKING, start, null), new Rental(State.RETURNED, start, at)};
        int[] w = {28, 18, 18};
        row(w, "들어온 일", "타는 중", "확인 중", "반납됨");
        record In(String name, java.util.function.UnaryOperator<Rental> act) { }
        var ins = new In[]{new In("반납하기를 누름", Rental::requestReturn), new In("잠김, 확정한 그 시각", r -> r.lockConfirmed(at)), new In("잠김, 5분 뒤의 시각", r -> r.lockConfirmed(at.plusSeconds(300))),
                new In("잠김, 대여 전의 시각", r -> r.lockConfirmed(start.minusSeconds(60))), new In("시간 늘리기", Rental::extend)};
        for (var in : ins) {
            var cells = new Object[4]; cells[0] = in.name();
            for (int i = 0; i < 3; i++) { var s = states[i]; try { var n = in.act().apply(s); cells[i + 1] = n.equals(s) ? "그대로" : "→ " + ko(n.state()); } catch (IllegalStateException e) { cells[i + 1] = "거절"; } }
            row(w, cells);
        }
        say("확정한 뒤 다른 시각이 와도 처음 값은 그대로: %s", states[2].closedAt());
    }
    static String ko(State s) { return switch (s) { case ACTIVE -> "타는 중"; case CHECKING -> "확인 중"; case RETURNED -> "반납됨"; }; }
}
