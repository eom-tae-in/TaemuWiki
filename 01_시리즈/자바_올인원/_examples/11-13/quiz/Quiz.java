import java.util.*;
import java.util.stream.*;

/** 11-13 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        Map<Boolean, Long> m = Stream.of(1, 3, 5).collect(Collectors.partitioningBy(x -> x % 2 == 0, Collectors.counting()));
        System.out.println("퀴즈 1: " + m);
        try {
            System.out.println("퀴즈 2: " + Stream.of("a", "bb", "cc").collect(Collectors.toMap(String::length, s -> s)));
        } catch (IllegalStateException e) {
            System.out.println("퀴즈 2: " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
