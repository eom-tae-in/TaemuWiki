import java.util.function.Supplier;

public class Quiz {
    static String trace() {
        return StackWalker.getInstance().walk(s -> s.map(StackWalker.StackFrame::getMethodName).toList()).toString();
    }
    static String a(int n) { return n == 0 ? trace() : b(n - 1); }
    static String b(int n) { return a(n); }

    public static void main(String[] args) {
        Supplier<String> s = () -> a(2);
        System.out.println(s.get());
    }
}
