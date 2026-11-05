import java.util.Arrays;
import java.util.regex.Pattern;

/** split의 함정 다섯 가지 */
public class SplitTraps {
    static String show(String[] arr) {                    // 빈 문자열이 보이게 따옴표로 감싸서 출력
        return arr.length + "개 " + Arrays.stream(arr).map(x -> "\"" + x + "\"").toList();
    }

    public static void main(String[] args) {
        System.out.println("① \"a,b,,\".split(\",\")        = " + show("a,b,,".split(",")));
        System.out.println("   \"a,b,,\".split(\",\", -1)    = " + show("a,b,,".split(",", -1)));
        System.out.println("② \",a\".split(\",\")           = " + show(",a".split(",")));
        System.out.println("   \"\".split(\",\")             = " + show("".split(",")));
        System.out.println("③ \"1.2.3\".split(\".\")        = " + show("1.2.3".split(".")));
        System.out.println("   \"1.2.3\".split(\"\\\\.\")      = " + show("1.2.3".split("\\.")));
        System.out.println("   \"a|b\".split(\"|\")          = " + show("a|b".split("|")));
        System.out.println("   split(Pattern.quote(\"|\"))   = " + show("a|b".split(Pattern.quote("|"))));
        System.out.println("④ \"a  b\".split(\" \")          = " + show("a  b".split(" ")));
        System.out.println("   \" a  b \".strip().split(\"\\\\s+\") = " + show(" a  b ".strip().split("\\s+")));
        System.out.println("⑤ \"a1b22c\".splitWithDelimiters(\"\\\\d+\", 0) = " + show("a1b22c".splitWithDelimiters("\\d+", 0)));
    }
}
