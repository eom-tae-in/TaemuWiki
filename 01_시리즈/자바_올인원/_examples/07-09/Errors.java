/** 형식과 인자가 안 맞으면 — 실행 중 예외 */
public class Errors {
    static void tryFormat(String fmt, Object... args) {
        try {
            System.out.printf("%-12s → %s%n", fmt, String.format(fmt, args));
        } catch (RuntimeException e) {
            System.out.printf("%-12s → %s: %s%n", fmt, e.getClass().getSimpleName(), e.getMessage());
        }
    }
    public static void main(String[] args) {
        tryFormat("%d", "42");           // 문자열에 %d
        tryFormat("%d", 4.2);            // 실수에 %d
        tryFormat("%d", 42L);            // long은 OK
        tryFormat("%s %s", "하나");       // 인자 부족
        tryFormat("%s", "하나", "둘");     // 인자 남음 → 조용히 무시
        tryFormat("%q", 1);              // 없는 변환
        tryFormat("100%", 1);            // % 뒤에 아무것도
        tryFormat("%.2d", 1);            // 정수에 정밀도
    }
}
