/** 안티패턴: 예외를 흐름 제어에 쓰기 — 정상 경로에서 예외가 자주 나면 얼마나 느릴까 (대략적인 측정) */
public class ControlFlow {
    static boolean isNumberByException(String s) {
        try { Integer.parseInt(s); return true; } catch (NumberFormatException e) { return false; }
    }
    static boolean isNumberByCheck(String s) {
        if (s.isEmpty() || s.length() > 9) return false;
        for (int i = 0; i < s.length(); i++) if (!Character.isDigit(s.charAt(i))) return false;
        return true;
    }
    public static void main(String[] args) {
        String[] inputs = new String[1_000_000];
        for (int i = 0; i < inputs.length; i++) inputs[i] = (i % 2 == 0) ? String.valueOf(i % 10000) : "x" + i;   // 절반이 숫자 아님
        for (int round = 1; round <= 3; round++) {
            long t0 = System.nanoTime(); int c1 = 0;
            for (String s : inputs) if (isNumberByException(s)) c1++;
            long t1 = System.nanoTime(); int c2 = 0;
            for (String s : inputs) if (isNumberByCheck(s)) c2++;
            long t2 = System.nanoTime();
            System.out.printf("%d회차: 예외로 판단 %4d ms, 직접 검사 %3d ms (둘 다 %d개 숫자)%n",
                              round, (t1 - t0) / 1_000_000, (t2 - t1) / 1_000_000, c1);
        }
    }
}
