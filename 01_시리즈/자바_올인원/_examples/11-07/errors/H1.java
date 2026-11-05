import java.util.function.*;
// H1: UnaryOperator끼리 andThen하면 결과는 Function
class H1 {
    UnaryOperator<String> trim = String::trim;
    UnaryOperator<String> upper = String::toUpperCase;
    UnaryOperator<String> both = trim.andThen(upper);
}
