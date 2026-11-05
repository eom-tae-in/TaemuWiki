import java.util.*;
import java.util.stream.*;
// P1: IntStream에는 Collector를 받는 collect가 없어요
class P1 {
    List<Integer> f() {
        return IntStream.range(0, 3).collect(Collectors.toList());
    }
}
