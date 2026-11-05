import java.util.regex.*;

/** 전방·후방 탐색: 글자를 "소비하지 않고" 조건만 확인 */
public class Lookaround {
    // 8자 이상, 숫자 하나 이상, 영문자 하나 이상, 공백 없음
    static final Pattern PASSWORD = Pattern.compile("^(?=.*\\d)(?=.*[A-Za-z])\\S{8,}$");

    public static void main(String[] args) {
        for (String pw : new String[]{"abc12345", "abcdefgh", "12345678", "ab12 cd34", "a1"}) {
            System.out.printf("① %-10s → %b%n", pw, PASSWORD.matcher(pw).matches());
        }
        // 천 단위 쉼표: "앞에 숫자가 있고(?<=\d), 뒤에 숫자 3개 묶음이 끝까지 이어지는(?=(\d{3})+$)" 위치
        System.out.println("② " + "1234567".replaceAll("(?<=\\d)(?=(\\d{3})+$)", ","));
        // 원(₩) 뒤의 숫자만 꺼내기 — 후방 탐색은 결과에 포함되지 않음
        System.out.println("③ " + Pattern.compile("(?<=₩)[\\d,]+").matcher("가격 ₩12,000 / $30").results().map(MatchResult::group).toList());
        // 역참조: 같은 단어가 연속으로 두 번
        System.out.println("④ " + Pattern.compile("\\b(\\w+) \\1\\b").matcher("this is is a test test").results().map(MatchResult::group).toList());
    }
}
