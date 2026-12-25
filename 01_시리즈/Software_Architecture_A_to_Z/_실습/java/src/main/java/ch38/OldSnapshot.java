package ch38;

import static kit.Kit.*;

import java.util.*;

/** 더하는 코드의 버그를 고쳤어요. 옛 코드로 만든 스냅샷은 어떻게 될까요? */
public class OldSnapshot {
    record Event(int version, String kind, int points) { }
    static final List<Event> STREAM = List.of(new Event(1, "지급", 1000), new Event(2, "지급", 200), new Event(3, "취소", 200), new Event(4, "지급", 300));

    //#region fold
    /** 1판의 버그: "취소"를 빼지 않고 지나쳤어요. 2판에서 고쳤어요. */
    static int apply(int code, int balance, Event e) {
        if (e.kind().equals("지급")) return balance + e.points();
        return code == 1 ? balance : balance - e.points();
    }
    record Snapshot(int code, int version, int balance) { }

    static int now(int code, Snapshot s, boolean checkCode) {
        if (checkCode && s.code() != code) s = new Snapshot(code, 0, 0);   // 버려요
        int balance = s.balance();
        for (var e : STREAM) if (e.version() > s.version())
            balance = apply(code, balance, e);
        return balance;
    }
    //#endregion

    public static void main(String[] args) {
        int b = 0; for (var e : STREAM.subList(0, 3)) b = apply(1, b, e);
        var old = new Snapshot(1, 3, b); int[] w = {44}; row(w, "고친 코드로 지금 잔액을 만들면", "잔액");
        row(w, "이력을 처음부터", "%,d점".formatted(now(2, new Snapshot(2, 0, 0), true)));
        row(w, "옛 스냅샷(3번까지)에서 이어서", "%,d점".formatted(now(2, old, false)));
        row(w, "스냅샷을 만든 코드의 판을 보고 버리면", "%,d점".formatted(now(2, old, true)));
    }
}
