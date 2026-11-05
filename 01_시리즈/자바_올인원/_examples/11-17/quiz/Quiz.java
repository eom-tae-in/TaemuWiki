import java.util.*;
import java.util.function.*;

/** 11-17 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        int[] calls = {0};
        Supplier<String> make = () -> { calls[0]++; return "new"; };
        Optional<String> o = Optional.of("old");
        o.orElse(make.get());
        o.orElseGet(make);
        System.out.println("퀴즈 1: " + calls[0]);

        Optional<String> p = Optional.of("  ");
        System.out.println("퀴즈 2: " + p.map(String::trim).filter(s -> !s.isEmpty()).orElse("빈 값"));
    }
}
