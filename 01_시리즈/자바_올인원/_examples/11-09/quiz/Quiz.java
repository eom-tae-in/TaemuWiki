import java.util.*;
import java.util.stream.*;

/** 11-09 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        String s = "a😀b";
        System.out.println("퀴즈 1: " + s.length() + " " + s.chars().count() + " " + s.codePoints().count());

        List<String> names = Arrays.asList("a", null, "b");
        System.out.println("퀴즈 2: " + names.stream().flatMap(Stream::ofNullable).count() + " " + names.stream().count());
    }
}
