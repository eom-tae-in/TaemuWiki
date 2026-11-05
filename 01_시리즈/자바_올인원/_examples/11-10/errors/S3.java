import java.util.*;
import java.util.stream.*;
// S3: IntStream에서 바로 toList()? (Stream<Integer>가 아니에요)
class S3 {
    List<Integer> f() {
        return IntStream.range(0, 3).toList();
    }
}
