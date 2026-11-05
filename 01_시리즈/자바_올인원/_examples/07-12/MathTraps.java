/** Math의 함정과 안전한 대안 */
public class MathTraps {
    public static void main(String[] args) {
        // ① 절댓값이 음수?
        System.out.println("① Math.abs(Integer.MIN_VALUE) = " + Math.abs(Integer.MIN_VALUE));
        try { Math.absExact(Integer.MIN_VALUE); } catch (ArithmeticException e) { System.out.println("   absExact → " + e.getMessage()); }

        // ② 넘치면 조용히 돌아가는 산술 vs 예외를 던지는 Exact
        int big = Integer.MAX_VALUE;
        System.out.println("② MAX + 1 = " + (big + 1));
        try { Math.addExact(big, 1); } catch (ArithmeticException e) { System.out.println("   addExact → " + e.getMessage()); }
        try { Math.toIntExact(3_000_000_000L); } catch (ArithmeticException e) { System.out.println("   toIntExact(30억) → " + e.getMessage()); }
        System.out.println("   (int) 3_000_000_000L = " + (int) 3_000_000_000L);

        // ③ 음수 나눗셈: / 와 % 는 0 쪽으로, floorDiv/floorMod 는 아래로
        System.out.printf("③ -7 / 2 = %d, -7 %% 2 = %d   floorDiv = %d, floorMod = %d   ceilDiv(18+) = %d%n",
                -7 / 2, -7 % 2, Math.floorDiv(-7, 2), Math.floorMod(-7, 2), Math.ceilDiv(-7, 2));
        System.out.println("   요일 계산: (3 - 5) % 7 = " + ((3 - 5) % 7) + ", floorMod(3 - 5, 7) = " + Math.floorMod(3 - 5, 7));

        // ④ 반올림 세 가지
        for (double v : new double[]{2.5, 3.5, -2.5, -2.6}) {
            System.out.printf("④ %5.1f  round=%3d  rint=%5.1f  floor=%5.1f  ceil=%5.1f%n", v, Math.round(v), Math.rint(v), Math.floor(v), Math.ceil(v));
        }

        // ⑤ 이름이 헷갈리는 상수
        System.out.println("⑤ Integer.MIN_VALUE = " + Integer.MIN_VALUE + ", Double.MIN_VALUE = " + Double.MIN_VALUE
                + " (양수!), 가장 작은 double = " + -Double.MAX_VALUE);

        // ⑥ clamp(21+): 범위 안으로 밀어 넣기
        System.out.println("⑥ clamp(150, 0, 100) = " + Math.clamp(150, 0, 100) + ", clamp(-5L, 0, 100) = " + Math.clamp(-5L, 0, 100)
                + ", clamp(0.75, 0.0, 0.5) = " + Math.clamp(0.75, 0.0, 0.5));

        // ⑦ 거듭제곱은 double
        System.out.println("⑦ Math.pow(2, 10) = " + Math.pow(2, 10) + ", (long) Math.pow(10, 18) = "
                + ((long) Math.pow(10, 18)) + ", 1L << 62 = " + (1L << 62) + ", (long) Math.pow(3, 39) = " + (long) Math.pow(3, 39) + " (정확값 4052555153018976267)");
    }
}
