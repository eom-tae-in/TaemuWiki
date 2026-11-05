import java.util.*;
import java.util.stream.*;

/** 일부러 컴파일되지 않는 줄: Stream과 Map은 Iterable이 아니다 */
public class NotIterable {
    void f(Stream<String> s, Map<String, Integer> m) {
        for (String x : s) { }                          // (a)
        for (String k : m) { }                          // (b)
        for (String x : (Iterable<String>) s::iterator) { }   // OK: 메서드 참조로 Iterable을 만든다(한 번만 돌 수 있음)
    }
}
