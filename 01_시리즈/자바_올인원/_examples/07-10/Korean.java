import java.util.regex.*;

/** 한글과 정규식: \w는 기본적으로 ASCII만 */
public class Korean {
    static boolean find(String regex, String s) { return Pattern.compile(regex).matcher(s).find(); }
    static String all(String regex, String s) { return Pattern.compile(regex).matcher(s).results().map(MatchResult::group).toList().toString(); }

    public static void main(String[] args) {
        String s = "자바Java 21버전!";
        System.out.println("① \\w+          : " + all("\\w+", s));
        System.out.println("② (?U)\\w+      : " + all("(?U)\\w+", s));
        System.out.println("③ [가-힣]+       : " + all("[가-힣]+", s));
        System.out.println("④ \\p{IsHangul}+ : " + all("\\p{IsHangul}+", "한글 ㅎㄱ 자모 ㅏ"));
        System.out.println("⑤ [가-힣]+(자모 포함?): " + all("[가-힣]+", "한글 ㅎㄱ 자모 ㅏ"));
        System.out.println("⑥ \\p{L}+        : " + all("\\p{L}+", "Java 자바 Ява ジャバ"));
    }
}
