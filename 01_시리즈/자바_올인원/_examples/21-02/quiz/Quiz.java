import org.slf4j.helpers.FormattingTuple;
import org.slf4j.helpers.MessageFormatter;

// 실행: java -cp slf4j-api-1.7.36.jar Quiz.java   (SLF4J가 {}를 채우는 규칙 그대로)
public class Quiz {
    static void show(String pattern, Object... args) {
        FormattingTuple t = MessageFormatter.arrayFormat(pattern, args);
        System.out.println(t.getMessage() + " | " + (t.getThrowable() == null ? "-" : t.getThrowable().getMessage()));
    }

    public static void main(String[] a) {
        show("{} + {} = {}", 1, 2);
        show("값 {}", 1, 2);
        show("집합 \\{} 와 {}", "a");
        show("배열 {}", (Object) new int[] { 1, 2 });
        show("실패 {}", new RuntimeException("x"));
        show("주문 {} 실패: {}", "A-17", new RuntimeException("y"));
    }
}
