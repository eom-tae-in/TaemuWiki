import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongUnaryOperator;

/** 값을 고르는 방법마다 어떤 결함을 잡는지 봐요. java Boundary.java */
public class Boundary {
    // #region right
    static final long FREE = 3600;                                   // 무료 60분

    static long over(long used) { return used <= FREE ? 0 : used - FREE; }
    static long fee(long over)  { return over == 0 ? 0 : 200 * (1 + (over - 1) / 600); }
    static long price(long used) { return fee(over(used)); }
    // #endregion

    public static void main(String[] args) {
        // #region mutants
        Map<String, LongUnaryOperator> wrong = new LinkedHashMap<>();
        wrong.put("600초를 두 구간으로 셈", s -> over(s) == 0 ? 0 : 200 * (1 + over(s) / 600));
        wrong.put("다 채운 구간만 셈",      s -> 200 * (over(s) / 600));
        wrong.put("1초까지 무료",           s -> over(s) <= 1 ? 0 : price(s));
        wrong.put("최소 200원",             s -> Math.max(200, price(s)));
        wrong.put("최대 600원",             s -> Math.min(600, price(s)));
        wrong.put("60분 정각만 무료로 봄",  s -> s == FREE ? 0 : 200 * (1 + (s - FREE - 1) / 600));
        // #endregion

        // #region values
        Map<String, long[]> picks = new LinkedHashMap<>();
        picks.put("가운데 값", new long[]{1800, FREE + 300, FREE + 900, FREE + 1500});
        picks.put("2값 경계", new long[]{FREE, FREE + 1,
            FREE + 600, FREE + 601, FREE + 1200, FREE + 1201});
        picks.put("3값 경계", new long[]{FREE - 1, FREE, FREE + 1, FREE + 2,
                FREE + 599, FREE + 600, FREE + 601, FREE + 602,
                FREE + 1199, FREE + 1200, FREE + 1201, FREE + 1202});
        // #endregion

        System.out.printf("%-14s %s%n", "값의 수", picks.values().stream().map(v -> v.length + "개").toList());
        for (var w : wrong.entrySet()) {
            StringBuilder line = new StringBuilder(w.getKey());
            for (var p : picks.entrySet()) line.append(" | ").append(p.getKey()).append(' ').append(first(w.getValue(), p.getValue()));
            long at = -1;
            for (long s = 0; s <= FREE + 3600 && at < 0; s++) if (w.getValue().applyAsLong(s) != price(s)) at = s;
            System.out.println(line + " | 전부 넣으면 처음 틀리는 이용 시간 " + at + "초(초과 " + Math.max(0, at - FREE) + "초)");
        }
    }

    /** 처음으로 답이 달라진 값. 없으면 "놓침". */
    static String first(LongUnaryOperator w, long[] values) {
        for (long v : values)
            if (w.applyAsLong(v) != price(v))
                return "잡음(" + v + "초: 기대 " + price(v) + ", 실제 " + w.applyAsLong(v) + ")";
        return "놓침";
    }
}
