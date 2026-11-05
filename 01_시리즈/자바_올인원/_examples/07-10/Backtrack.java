import java.util.regex.*;

/** 재앙적 백트래킹: 입력이 조금만 길어져도 시간이 폭증 */
public class Backtrack {
    static long time(Pattern p, String s) {
        long t0 = System.nanoTime();
        p.matcher(s).matches();
        return (System.nanoTime() - t0) / 1_000_000;
    }

    public static void main(String[] args) {
        // ① 교과서 예제 (a+)+b — 요즘 JDK는 이 모양을 기억(memoization)으로 막아 줘요
        Pattern classic = Pattern.compile("(a+)+b");
        System.out.println("① (a+)+b, a×30 + \"!\" : " + time(classic, "a".repeat(30) + "!") + " ms");
        // 그런데 패턴 어디에든 역참조(\\2)가 있으면 이 보호가 꺼져요
        Pattern withRef = Pattern.compile("(a+)+b(x)?\\2");
        for (int n = 18; n <= 26; n += 2) {
            System.out.printf("   (a+)+b(x)?\\2, a×%d + \"!\" : %,d ms%n", n, time(withRef, "a".repeat(n) + "!"));
        }

        // ② 실무형: "쉼표로 끝나는 필드가 10개 있고 END로 끝나는 줄"
        Pattern evil = Pattern.compile("^(.*,){10}END$");      // .* 가 쉼표까지 삼켰다 뱉었다 반복
        Pattern safe = Pattern.compile("^([^,]*,){10}END$");   // 필드 안에 쉼표가 올 수 없음을 명시
        for (int n = 12; n <= 30; n += 3) {
            String line = "a,".repeat(n) + "!";                // END가 없어서 결국 실패하는 줄
            System.out.printf("② 필드 %2d개   (.*,){10}: %,6d ms    ([^,]*,){10}: %d ms%n", n, time(evil, line), time(safe, line));
        }

        // ③ 반복되는 그룹 + 아주 긴 입력 → 재귀가 깊어져 스택 넘침
        String longInput = "ab".repeat(50_000);
        try {
            System.out.println("③ (a|b)* 10만 글자: " + Pattern.compile("(a|b)*").matcher(longInput).matches());
        } catch (StackOverflowError e) {
            System.out.println("③ (a|b)* 10만 글자: StackOverflowError");
        }
        System.out.println("   [ab]*  10만 글자: " + Pattern.compile("[ab]*").matcher(longInput).matches());
    }
}
