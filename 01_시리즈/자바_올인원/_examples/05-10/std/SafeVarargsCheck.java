import java.util.*;
// @SafeVarargs는 재정의될 수 없는 메서드(static, final, private, 생성자)에만
class SafeVarargsCheck {
    @SafeVarargs static <T> List<T> ok(T... xs) { return List.of(xs); }
    @SafeVarargs <T> List<T> notOk(T... xs) { return List.of(xs); }
}
