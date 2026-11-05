import java.util.*;
import java.util.function.IntPredicate;

public class Quiz {
    public static void main(String[] args) {
        IntPredicate original = n -> n >= 18;                          // 성인인가
        Map<String, IntPredicate> mutants = new LinkedHashMap<>();
        mutants.put(">", n -> n > 18);
        mutants.put("<", n -> n < 18);
        mutants.put("항상 참", n -> true);
        mutants.put(">= 17", n -> n >= 17);
        mutants.put(">= 19", n -> n >= 19);

        Map<String, int[]> suites = new LinkedHashMap<>();
        suites.put("A", new int[] { 30, 5 });
        suites.put("B", new int[] { 30, 5, 18 });
        suites.put("C", new int[] { 30, 5, 18, 17 });

        for (var s : suites.entrySet()) {
            List<String> survived = new ArrayList<>();
            for (var m : mutants.entrySet()) {
                boolean killed = Arrays.stream(s.getValue()).anyMatch(n -> m.getValue().test(n) != original.test(n));
                if (!killed) survived.add(m.getKey());
            }
            System.out.println(s.getKey() + " " + (mutants.size() - survived.size()) + "/" + mutants.size() + " " + survived);
        }
    }
}
