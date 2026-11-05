import java.util.*;
import java.util.stream.*;
// O1: OptionalInt에는 map이 없어요
class O1 {
    OptionalInt f() {
        return IntStream.of(3, 9, 4).max().map(x -> x * 2);
    }
}
