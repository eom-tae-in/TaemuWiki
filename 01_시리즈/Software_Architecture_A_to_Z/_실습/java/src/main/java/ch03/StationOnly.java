package ch03;

import static kit.Kit.*;

import java.util.Set;
import java.util.function.Function;

/** "지정 대여소에 반납한 것만 300점"으로 바뀌었는데, 지금 반납 사실에는 대여소가 없어요. */
public class StationOnly {
    //#region fact
    /** 지금 약속한 반납 사실. 어디에 반납했는지는 적혀 있지 않아요. */
    record Returned(String rental, String station) {
        Returned(String rental) { this(rental, null); }
    }
    static final Set<String> CHOSEN = Set.of("S1");

    /** 모르면 모른다고 해요. 추측한 금액을 돌려주지 않아요. */
    static String decide(Returned e) {
        if (e.station() == null) return "보류";
        return CHOSEN.contains(e.station()) ? "300점" : "0점";
    }
    //#endregion

    public static void main(String[] args) {
        // 실제로는 S1, S2, S1에 반납했지만 옛 계약으로는 전해지지 않았어요
        String[] real = {"S1", "S2", "S1"};
        int[] w = {25, 14, 14, 14};
        row(w, "방법", "R1(실제 S1)", "R2(실제 S2)", "R3(실제 S1)");
        show(w, "빈칸이면 S1로 여기기", real, e -> "300점");
        show(w, "빈칸이면 0점", real, e -> "0점");
        show(w, "모르면 보류하기", real, e -> decide(e));
        int[] n = {0}; Function<Returned, String> v2 = e -> decide(new Returned(e.rental(), real[n[0]++]));
        show(w, "대여소를 담은 새 계약", real, v2);
    }

    static void show(int[] w, String name, String[] real, Function<Returned, String> rule) {
        Object[] cells = new Object[4]; cells[0] = name;
        for (int i = 0; i < 3; i++) {
            String got = rule.apply(new Returned("R" + (i + 1))), want = CHOSEN.contains(real[i]) ? "300점" : "0점";
            cells[i + 1] = got + (got.startsWith("보류") ? "" : got.equals(want) ? " 맞음" : " 틀림");
        }
        row(w, cells);
    }
}
