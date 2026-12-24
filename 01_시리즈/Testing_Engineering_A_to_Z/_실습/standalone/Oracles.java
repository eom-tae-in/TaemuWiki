import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.LongUnaryOperator;

/** 같은 구현을 서로 다른 정답의 출처로 검사해요. java Oracles.java */
public class Oracles {
    static long right(long s) { return s == 0 ? 0 : 200 * (1 + (s - 1) / 600); }

    // #region oracles
    /** 약속에서 손으로 옮긴 예 */
    static boolean examples(LongUnaryOperator f) {
        long[][] table = {{0, 0}, {1, 200}, {600, 200}, {601, 400}, {1200, 400}, {1201, 600}};
        for (long[] row : table) if (f.applyAsLong(row[0]) != row[1]) return false;
        return true;
    }

    /** 다른 방법으로 다시 계산: 요금이 새로 붙는 순간(1초, 601초, …)을 하나씩 세요 */
    static boolean counting(LongUnaryOperator f) {
        for (long s = 0; s <= 3600; s++) {
            long won = 0;
            for (long start = 1; start <= s; start += 600) won += 200;
            if (f.applyAsLong(s) != won) return false;
        }
        return true;
    }

    /** 지난 버전과 같은가. 지난 버전에도 600초 결함이 있었어요 */
    static boolean sameAsBefore(LongUnaryOperator f) {
        for (long s = 0; s <= 3600; s++) if (f.applyAsLong(s) != (s == 0 ? 0 : 200 * (1 + s / 600))) return false;
        return true;
    }

    /** 정답을 몰라도 성립하는 관계 셋: 줄지 않는다, 200의 배수, 600초 늘면 200원 는다 */
    static boolean relations(LongUnaryOperator f) {
        for (long s = 0; s <= 3000; s++) {
            long won = f.applyAsLong(s);
            if (f.applyAsLong(s + 1) < won || won % 200 != 0 || f.applyAsLong(s + 600) != won + 200) return false;
        }
        return true;
    }

    /** 제품의 계산식을 그대로 옮긴 기대값 */
    static boolean copied(LongUnaryOperator f, LongUnaryOperator copy) {
        for (long s = 0; s <= 3600; s++) if (f.applyAsLong(s) != copy.applyAsLong(s)) return false;
        return true;
    }
    // #endregion

    public static void main(String[] args) {
        Map<String, LongUnaryOperator> code = new LinkedHashMap<>();
        code.put("맞는 구현", Oracles::right);
        code.put("600초를 두 구간으로 셈", s -> s == 0 ? 0 : 200 * (1 + s / 600));
        code.put("다 채운 구간만 셈", s -> 200 * (s / 600));
        code.put("언제나 0원", s -> 0);
        code.put("최대 600원", s -> Math.min(600, right(s)));
        for (var e : code.entrySet()) {
            var f = e.getValue();
            System.out.printf("%s | 약속의 예 %s | 따로 세기 %s | 지난 버전 %s | 관계 %s | 베낀 식 %s%n", e.getKey(),
                    v(examples(f)), v(counting(f)), v(sameAsBefore(f)), v(relations(f)), v(copied(f, f)));
        }
    }

    static String v(boolean ok) { return ok ? "통과" : "실패"; }
}
