import java.util.function.*;
// H4: 메서드 참조에 바로 .negate()
class H4 {
    Predicate<String> notEmpty = String::isEmpty.negate();
}
