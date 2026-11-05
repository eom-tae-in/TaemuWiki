import java.util.*;
import java.util.stream.*;

/** 11-08 퀴즈 1·2 확인용 */
public class Quiz {
    public static void main(String[] args) {
        System.out.print("퀴즈 1: ");
        Stream<String> s = Stream.of("a", "b", "c").filter(x -> { System.out.print(x); return true; });
        System.out.print("|");
        s.findFirst();
        System.out.println();

        List<String> list = new ArrayList<>(List.of("x", "y"));
        Stream<String> st = list.stream();
        list.add("z");
        System.out.println("퀴즈 2: " + st.map(String::toUpperCase).toList());
    }
}
