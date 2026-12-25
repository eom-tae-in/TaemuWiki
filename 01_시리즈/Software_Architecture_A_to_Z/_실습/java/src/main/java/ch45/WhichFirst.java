package ch45;

import static kit.Kit.*;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** 되돌릴 수 없는 단계를 어디에 둘까요. 단계마다 한 번씩 실패시켜요. */
public class WhichFirst {
    //#region steps
    /** undo가 false면 되돌릴 방법이 없어요. */
    record Step(String name, String leaves, boolean undo) { }
    static final Step HOLD = new Step("자전거 확보", "확보", true),
            DEPOSIT = new Step("보증금 확인", "보증금", true),
            OPEN = new Step("자물쇠 열기", "열린 자물쇠", false);

    static Set<String> run(List<Step> plan, Step fails) {
        var left = new LinkedHashSet<String>();
        var done = new ArrayDeque<Step>();
        for (var s : plan) {
            if (s == fails) {                            // 거꾸로 되돌려요
                for (var d : done) if (d.undo()) left.remove(d.leaves());
                return left;
            }
            left.add(s.leaves()); done.push(s);
        }
        return left;
    }
    //#endregion
    public static void main(String[] args) {
        int[] w = {42, 18}; row(w, "차례", "실패한 단계", "되돌린 뒤 남은 것");
        for (var plan : List.of(List.of(HOLD, DEPOSIT, OPEN), List.of(OPEN, HOLD, DEPOSIT))) for (var f : plan) {
            var left = run(plan, f); row(w, String.join(", ", plan.stream().map(Step::name).toList()), f.name(), left.isEmpty() ? "없음" : String.join(", ", left));
        }
    }
}
