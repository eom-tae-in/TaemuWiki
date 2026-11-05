// 제네릭: 실행 중에 확인할 수 없는 타입 인자는 안 돼요 (타입 소거)
import java.util.*;
class R4 {
    boolean test(Object o) { return o instanceof List<String> list; }
}
