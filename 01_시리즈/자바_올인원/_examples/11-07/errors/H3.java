import java.util.function.*;
// H3: 대상 타입 없는 람다에 바로 .andThen
class H3 {
    Function<Integer, Integer> f = (x -> x + 1).andThen(x -> x * 2);
}
