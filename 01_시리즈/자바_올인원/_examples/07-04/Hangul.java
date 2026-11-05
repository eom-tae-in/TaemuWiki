import java.util.*;

/** 한글 음절은 "계산으로" 만들어져 있어요 — 초성 검색 만들기 */
public class Hangul {
    static final char[] CHO = "ㄱㄲㄴㄷㄸㄹㅁㅂㅃㅅㅆㅇㅈㅉㅊㅋㅌㅍㅎ".toCharArray();          // 19개
    static final char[] JUNG = "ㅏㅐㅑㅒㅓㅔㅕㅖㅗㅘㅙㅚㅛㅜㅝㅞㅟㅠㅡㅢㅣ".toCharArray();      // 21개
    static final String[] JONG = {"", "ㄱ", "ㄲ", "ㄳ", "ㄴ", "ㄵ", "ㄶ", "ㄷ", "ㄹ", "ㄺ", "ㄻ", "ㄼ", "ㄽ", "ㄾ", "ㄿ", "ㅀ",
            "ㅁ", "ㅂ", "ㅄ", "ㅅ", "ㅆ", "ㅇ", "ㅈ", "ㅊ", "ㅋ", "ㅌ", "ㅍ", "ㅎ"};               // 28개(받침 없음 포함)

    static boolean isSyllable(char c) { return c >= '가' && c <= '힣'; }

    static String decompose(char c) {
        int idx = c - '가';                          // 0 ~ 11171
        return "" + CHO[idx / (21 * 28)] + JUNG[(idx % (21 * 28)) / 28] + JONG[idx % 28];
    }

    static String choseong(String s) {
        StringBuilder sb = new StringBuilder();
        for (char c : s.toCharArray()) sb.append(isSyllable(c) ? CHO[(c - '가') / (21 * 28)] : c);
        return sb.toString();
    }

    public static void main(String[] args) {
        System.out.println("① 음절 수 = " + ('힣' - '가' + 1) + " = 19 × 21 × 28 = " + 19 * 21 * 28);
        System.out.println("② '한' = U+" + Integer.toHexString('한').toUpperCase() + " → " + decompose('한')
                + ", '값' → " + decompose('값') + ", '가' → " + decompose('가'));
        char built = (char) ('가' + (18 * 21 + 0) * 28 + 4);   // ㅎ(18) + ㅏ(0) + ㄴ(4)
        System.out.println("③ 계산으로 만든 글자: " + built);

        List<String> names = List.of("한글날", "홍길동", "하늘", "자바", "한국어 문법");
        String query = "ㅎㄱ";
        System.out.println("④ 초성 \"" + query + "\" 검색: "
                + names.stream().filter(n -> choseong(n).contains(query)).toList());
    }
}
