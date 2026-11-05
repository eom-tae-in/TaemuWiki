import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Quiz {
    class Inner { }

    public static void main(String[] args) {
        String s = "  hi  ";
        System.out.println(s.trim().length() + " " + s.strip().length() + " " + " \t".isBlank() + " " + "".isEmpty());

        long n = "a\nb\r\nc\n".lines().count();
        List<String> kept = Stream.of("x", "", "y", " ").filter(Predicate.not(String::isBlank)).collect(Collectors.toList());
        System.out.println(n + " " + "ab".repeat(3) + " " + kept);

        BiFunction<Integer, Integer, Integer> mul = (var a, var b) -> a * b;
        System.out.println(Optional.empty().isEmpty() + " " + mul.apply(6, 7) + " " + Character.toString(0x1F600).length() + " "
                + Inner.class.getNestHost().getSimpleName());
    }
}
