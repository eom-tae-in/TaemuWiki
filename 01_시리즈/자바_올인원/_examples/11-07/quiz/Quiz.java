import java.util.*;
import java.util.function.*;

/** 11-07 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        Function<String, String> a = s -> s + "A", b = s -> s + "B", c = s -> s + "C";
        System.out.println("퀴즈 1: " + a.andThen(b).compose(c).apply("x"));

        List<String> seen = new ArrayList<>();
        Predicate<Integer> pos = x -> { seen.add("pos"); return x > 0; };
        Predicate<Integer> even = x -> { seen.add("even"); return x % 2 == 0; };
        System.out.println("퀴즈 2: " + pos.negate().or(even).test(-1) + " " + seen);
    }
}
