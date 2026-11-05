/** 가드는 위에서부터 차례로: 실패하면 "다음 case부터" 다시 맞춰 봐요 */
public class GuardOrder {
    static boolean check(String tag, boolean result) {
        System.out.print(tag + (result ? "✓ " : "✗ "));
        return result;
    }
    static String classify(Object o) {
        return switch (o) {
            case String s when check("긴문자열?", s.length() > 5) -> "긴 문자열";
            case String s when check("빈문자열?", s.isEmpty())    -> "빈 문자열";
            case CharSequence cs when check("글자들?", true)     -> "짧은 글자들";
            case Integer i when check("양수?", i > 0)          -> "양수";
            default -> "기타";
        };
    }
    public static void main(String[] args) {
        for (Object o : new Object[] { "hello world", "", "hi", 5, -5, 3.0 }) {
            System.out.print(String.valueOf(o).isEmpty() ? "\"\"" : o);
            System.out.print("  → ");
            System.out.println("= " + classify(o));
        }
    }
}
