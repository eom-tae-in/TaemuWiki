import java.util.*;
import java.util.stream.*;

/** 11-10 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        System.out.println("퀴즈 1: " + Stream.of(1, 2, 3, 4, 5, 1).dropWhile(x -> x < 3).filter(x -> x < 3).toList());

        List<String> log = new ArrayList<>();
        Stream.of("a", "b", "c", "d").peek(x -> log.add("p" + x)).map(String::toUpperCase).limit(2).forEach(log::add);
        System.out.println("퀴즈 2: " + log);
    }
}
