import java.util.*;
import java.util.stream.*;
// K1: 문자열이 아닌 스트림에 joining
class K1 {
    String f(List<Integer> xs) {
        return xs.stream().collect(Collectors.joining(", "));
    }
}
