import java.util.*;
import java.util.stream.*;
// S2: mapMulti에 타입을 알려 주지 않으면 Stream<Object>
class S2 {
    List<String> f(List<Integer> xs) {
        return xs.stream().mapMulti((x, sink) -> sink.accept("n" + x)).toList();
    }
}
