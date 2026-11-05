import java.util.*;
import java.util.stream.*;
// S1: flatMap에 스트림이 아니라 리스트를 돌려주면
class S1 {
    List<String> f(List<List<String>> nested) {
        return nested.stream().flatMap(list -> list).toList();
    }
}
