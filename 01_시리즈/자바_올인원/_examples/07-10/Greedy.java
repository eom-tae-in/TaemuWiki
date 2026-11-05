import java.util.regex.*;

/** 탐욕적·게으른·소유적 수량자 */
public class Greedy {
    static void show(String label, String regex, String text) {
        System.out.printf("%-10s %-12s → %s%n", label, regex,
                Pattern.compile(regex).matcher(text).results().map(MatchResult::group).toList());
    }
    public static void main(String[] args) {
        String html = "<b>굵게</b> 그리고 <b>또</b>";
        show("탐욕적", "<b>.*</b>", html);
        show("게으른", "<b>.*?</b>", html);
        show("부정 클래스", "<b>[^<]*</b>", html);
        show("소유적", "\".*+\"", "\"abc\"");          // .*+ 가 끝 따옴표까지 먹고 돌려주지 않음 → 실패
        show("탐욕적", "\".*\"", "\"abc\"");
    }
}
