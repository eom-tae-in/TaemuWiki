import java.util.function.*;
// H2: Supplier에는 andThen이 없어요
class H2 {
    Supplier<String> s = () -> "a";
    Supplier<String> t = s.andThen(x -> x + "b");
}
