import java.util.regex.Pattern;

/** 자전거 번호(대문자 하나 뒤에 숫자 하나 이상)를 상태 표로 알아봐요. 그리고 위험한 정규식과 비교해요. */
public class Automaton {
    // region dfa
    //                          대문자 숫자 그 밖
    static final int[][] NEXT = {{1,   3,   3},      // 0 시작
                                 {3,   2,   3},      // 1 글자 하나를 봄
                                 {3,   2,   3},      // 2 숫자까지 봄 (여기서 끝나면 합격)
                                 {3,   3,   3}};     // 3 실패. 다시 못 나와요

    static boolean isBikeId(String s) {
        int state = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            state = NEXT[state][c >= 'A' && c <= 'Z' ? 0 : c >= '0' && c <= '9' ? 1 : 2];
        }
        return state == 2;
    }
    // endregion

    public static void main(String[] args) {
        for (String s : new String[]{"B17", "B", "17B", "B17x", ""}) System.out.printf("  %-6s %b%n", "\"" + s + "\"", isBikeId(s));
        System.out.println("  a를 n개 쓰고 끝에 !를 붙여 일부러 실패시켜요");
        for (int n : new int[]{20, 24, 26}) {
            System.out.printf("  n=%d", n);
            for (String regex : new String[]{"a+", "(a+)+", "(.*a){12}"}) {
                long t = System.nanoTime();
                Pattern.matches(regex, "a".repeat(n) + "!");
                System.out.printf("   %s %6.1f ms", regex, (System.nanoTime() - t) / 1e6);
            }
            System.out.println();
        }
    }
}
