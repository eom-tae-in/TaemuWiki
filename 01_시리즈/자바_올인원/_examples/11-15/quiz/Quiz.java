import java.util.*;
import java.util.function.*;
import java.util.stream.*;

/** 11-15 퀴즈 1·2 확인용 — 퀴즈 1은 병렬로 30번 돌려 순차 결과와 늘 같은지 봐요 */
public class Quiz {
    public static void main(String[] args) {
        List<Integer> list = IntStream.range(0, 20_000).boxed().toList();
        Map<String, Function<Stream<Integer>, Object>> cases = new LinkedHashMap<>();
        cases.put("A map→toList", s -> s.map(x -> x * 2).toList());
        cases.put("B forEach(out::add)", s -> { List<Integer> out = new ArrayList<>(); try { s.forEach(out::add); } catch (RuntimeException e) { return e.getClass().getSimpleName(); } return out; });
        cases.put("C reduce(0, a-b)", s -> s.reduce(0, (a, b) -> a - b));
        cases.put("D findAny", s -> s.filter(x -> x % 3 == 0).findAny().orElseThrow());
        cases.put("E filter→count", s -> s.filter(x -> x % 3 == 0).count());
        cases.forEach((k, f) -> {
            Object seq = f.apply(list.stream());
            int same = 0;
            for (int i = 0; i < 30; i++) if (seq.equals(f.apply(list.parallelStream()))) same++;
            System.out.println("퀴즈 1 " + k + ": 30번 중 순차와 같음 " + same + "번");
        });
        List<Integer> r = IntStream.range(0, 10).parallel().boxed().toList();
        StringBuilder sb = new StringBuilder();
        IntStream.range(0, 10).parallel().forEachOrdered(sb::append);
        System.out.println("퀴즈 2: " + r + " " + sb);
    }
}
