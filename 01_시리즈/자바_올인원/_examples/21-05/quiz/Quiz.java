import org.hamcrest.Matcher;

import java.util.*;

import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;

// 실행: java -cp "hamcrest-core-1.3.jar" Quiz.java
public class Quiz {
    static <T> void check(String label, T actual, Matcher<? super T> m) {
        try { assertThat(actual, m); System.out.println(label + " 통과"); }
        catch (AssertionError e) { System.out.println(label + " 실패:" + e.getMessage().replace("\n", "|")); }
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) {
        String id = "A-17";
        List<Integer> nums = List.of(3, 1, 2);
        check("1", id, both(startsWith("A-")).and(endsWith("7")));
        check("2", nums, hasItems(1, 2));
        check("3", nums, is(Arrays.asList(1, 2, 3)));
        check("4", id, anyOf(nullValue(), containsString("-1")));
        check("5", new String("A-17"), not(sameInstance(id)));
        check("6", 9000L, is(9000));
    }
}
