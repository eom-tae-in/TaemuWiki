import java.util.regex.Matcher;

/** replace vs replaceAll, 그리고 비교·검색의 작은 함정들 */
public class ReplaceTraps {
    public static void main(String[] args) {
        String path = "a.b.c";
        System.out.println("① replace(\".\", \"/\")    = " + path.replace(".", "/"));
        System.out.println("   replaceAll(\".\", \"/\") = " + path.replaceAll(".", "/") + "   ← 정규식 . = 아무 글자");
        try {
            System.out.println("price".replaceAll("price", "$5"));
        } catch (RuntimeException e) {                          // $5 = "5번 그룹"으로 해석
            System.out.println("② replaceAll(…, \"$5\") → " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
        System.out.println("   quoteReplacement → " + "price".replaceAll("price", Matcher.quoteReplacement("$5"))
                + ", replace → " + "price".replace("price", "$5"));

        System.out.println("③ \"abc\".matches(\"b\") = " + "abc".matches("b") + ", contains(\"b\") = " + "abc".contains("b")
                + "  ← matches는 전체가 맞아야 함");
        System.out.println("④ \"B\".compareTo(\"a\") = " + "B".compareTo("a") + ", \"10\".compareTo(\"9\") = " + "10".compareTo("9")
                + ", \"apple\".compareTo(\"app\") = " + "apple".compareTo("app"));
        System.out.println("⑤ \"hello\".indexOf(\"z\") = " + "hello".indexOf("z") + ", indexOf('l', 0, 3) = " + "hello".indexOf('l', 0, 3)
                + ", lastIndexOf('l') = " + "hello".lastIndexOf('l'));
        System.out.println("⑥ String.join(\",\", \"a\", null, \"c\") = " + String.join(",", "a", null, "c"));
        System.out.println("⑦ \"hi\".chars() = " + "hi".chars().boxed().toList() + "  ← 글자가 아니라 int");
    }
}
