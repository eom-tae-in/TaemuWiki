/** 부정 + || 와 삼항 연산자에서의 흐름 범위 */
public class Negation {
    static String check(Object o) {
        if (!(o instanceof String s) || s.isBlank()) return "빈 값";
        return "값: " + s.strip();
    }
    static int len(Object o) { return o instanceof String s ? s.length() : 0; }
    public static void main(String[] a) {
        System.out.println(check(null) + " | " + check("   ") + " | " + check(" hi ") + " | " + check(42));
        System.out.println(len("abcd") + " " + len(1));
    }
}
