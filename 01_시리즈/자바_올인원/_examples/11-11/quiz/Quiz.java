import java.util.*;
import java.util.stream.*;

/** 11-11 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        List<Integer> scores = List.of();
        System.out.println("퀴즈 1: " + scores.stream().allMatch(s -> s >= 60) + " " + scores.stream().anyMatch(s -> s >= 60));

        Optional<String> r = Stream.of("b", "a", "c").reduce((x, y) -> x.compareTo(y) <= 0 ? x : y);
        System.out.println("퀴즈 2: " + r.get() + " " + Stream.<String>empty().reduce(String::concat).isPresent());
    }
}
