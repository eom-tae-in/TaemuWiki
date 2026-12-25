package ch52;

import static kit.Kit.*;

import ch52.OldReturns.Ride;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/** 옛 코드가 지금 하는 일을 그대로 적어 두고(특성화 시험), 문서만 보고 새로 쓴 코드와 견줘요. */
public class Golden {
    static final Instant CUT = Instant.parse("2026-03-31T15:00:00Z"), NINE = CUT.plusSeconds(9 * 3600);
    //#region inputs
    /** 갈림길의 앞뒤를 모두 섞어요. */
    public static List<Ride> inputs() {
        var all = new ArrayList<Ride>();
        for (var bike : List.of("B17", "E05"))
            for (int min : new int[]{-5, 0, 2, 3, 30})
                for (var at : List.of(CUT.minusMillis(1), CUT,
                        NINE.minusMillis(1), NINE))
                    for (int cnt : new int[]{0, 9, 10})
                        for (var memo : new String[]{null, "비"})
                            all.add(new Ride(bike, min, at, cnt, memo));
        return all;
    }
    //#endregion
    //#region spec
    /** 남아 있는 문서만 보고 새로 쓴 것. */
    static int fromSpec(Ride r) {
        if (r.bike().startsWith("E")) return 0;       // 전기는 제외
        if (r.min() < 3) return 0;                    // 3분 미만 제외
        if (r.cnt() >= 10) return 0;                  // 하루 열 번까지
        return r.at().isBefore(CUT) ? 200 : 300;      // 4월 1일(한국)부터
    }
    //#endregion
    static String cause(Ride r, int was, int now) {
        boolean rain = r.memo() != null, night = !r.at().isBefore(CUT) && r.at().isBefore(NINE) && (now == 300);
        return rain && night ? "둘 다" : rain ? (now == 0 ? "비 오는 날 100점(원래 0점인 대여에도)" : "비 오는 날 100점") : night ? "4월 1일 0시~9시에 200점" : "모르는 차이";
    }
    static Map<String, Integer> compare(ToIntFunction<Ride> neu) {
        var by = new LinkedHashMap<String, Integer>(); for (var r : inputs()) { int was = OldReturns.calc(r), now = neu.applyAsInt(r); if (was != now) by.merge(cause(r, was, now), 1, Integer::sum); } return by;
    }
    public static void main(String[] args) {
        var all = inputs(); say("적어 둔 입력 %d가지, 나온 점수의 종류 %s", all.size(), new java.util.TreeSet<>(all.stream().map(OldReturns::calc).toList()));
        var by = compare(Golden::fromSpec); say("\n문서대로 새로 쓴 코드와 다른 것 %d가지", by.values().stream().mapToInt(i -> i).sum());
        int[] w = {42, 8}; by.forEach((k, v) -> row(w, "  " + k, v + "가지"));
        say("  두 차이가 서로를 가려 같아 보인 것: %d가지", all.stream().filter(r -> r.memo() != null && !r.at().isBefore(CUT) && r.at().isBefore(NINE) && OldReturns.calc(r) == fromSpec(r)).count());
        say("\n음수로 적힌 이용 시간(-5분)은 두 코드 모두 0점이에요: %s", all.stream().filter(r -> r.min() < 0 && r.memo() == null).allMatch(r -> OldReturns.calc(r) == 0 && fromSpec(r) == 0) ? "예" : "아니요");
    }
}
