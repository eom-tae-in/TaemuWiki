package ch53;

import static kit.Kit.*;

import ch52.Golden;
import ch52.OldReturns;
import ch52.OldReturns.Ride;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** 옛 계산을 문 뒤에 두고, 새 계산을 옆에서 견준 뒤, 조금씩 바꿔요. */
public class Swap {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z");
    //#region door
    /** 부르는 쪽은 이것만 알아요. */
    interface Points { int of(Ride r); }

    /** 답은 옛것이 하고, 새것은 옆에서 풀어만 봐요. */
    record Beside(Points old, Points neu, List<Ride> differ)
            implements Points {
        @Override public int of(Ride r) {
            int answer = old.of(r);
            try {
                if (neu.of(r) != answer) differ.add(r);
            } catch (RuntimeException e) {
                differ.add(r);                       // 새것이 죽어도 답은 나가요
            }
            return answer;
        }
    }
    //#endregion
    static int base(Ride r, Instant april) { if (r.bike().startsWith("E") || r.min() < 3 || r.cnt() >= 10) return 0; return r.at().isBefore(april) ? 200 : 300; }
    static int rain(Ride r) { return r.memo() != null && r.memo().contains("비") ? 100 : 0; }
    static final Instant NINE = CUT.plusSeconds(9 * 3600);
    static final int[] W = {44, 14, 16};
    /** 이용자가 받은 답이 옛것과 다른 수, 옆에서 알아낸 차이의 수. */
    static void step(String name, Points serve, List<Ride> differ) { int changed = 0; for (var r : Golden.inputs()) if (serve.of(r) != OldReturns.calc(r)) changed++; row(W, name, changed + "가지", differ == null ? "안 견줌" : differ.size() + "가지"); }

    public static void main(String[] args) {
        Points old = OldReturns::calc; row(W, "단계", "달라진 답", "옆에서 본 차이");
        step("문을 만들고 뒤에 옛것을 둠", old, null);
        var d1 = new ArrayList<Ride>(); step("새것을 옆에 둠(비 규칙을 빠뜨림)", new Beside(old, r -> base(r, NINE), d1), d1);
        var d2 = new ArrayList<Ride>(); Points same = r -> base(r, NINE) + rain(r); step("비 규칙을 옮김", new Beside(old, same, d2), d2);
        step("새것이 답함", same, null);
        step("따로 고침: 4월을 한국 자정부터", r -> base(r, CUT) + rain(r), null);
        say("\n[옮기면서 4월의 시각도 함께 고쳤다면]"); var d3 = new ArrayList<Ride>(); step("비 규칙을 옮긴 뒤", new Beside(old, r -> base(r, CUT) + rain(r), d3), d3);
    }
}
