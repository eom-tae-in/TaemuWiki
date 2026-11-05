import java.util.*;
import java.util.stream.*;
// K2: groupingBy의 기본 값은 List — 개수를 받으려면 counting()
class K2 {
    Map<Integer, Long> f(List<String> words) {
        return words.stream().collect(Collectors.groupingBy(String::length));
    }
}
