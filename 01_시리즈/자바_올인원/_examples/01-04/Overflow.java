/**
 * 01-04 실습 1 — 정수 오버플로를 직접 보기
 * 실행: java Overflow.java
 */
public class Overflow {
    public static void main(String[] args) {
        // ① 끝을 넘으면 반대쪽 끝으로
        int max = Integer.MAX_VALUE;
        System.out.println("① MAX_VALUE     = " + max);
        System.out.println("   MAX_VALUE + 1 = " + (max + 1));
        System.out.println("   MIN_VALUE - 1 = " + (Integer.MIN_VALUE - 1));

        // ② byte로 보면 원이 더 작아요 (256칸)
        byte b = 127;
        b++;
        System.out.println("② byte 127 + 1 = " + b);

        // ③ 절댓값인데 음수?
        System.out.println("③ Math.abs(MIN_VALUE) = " + Math.abs(Integer.MIN_VALUE));

        // ④ long에 담아도 계산은 int로 먼저 해요
        long microsPerDay = 24 * 60 * 60 * 1000 * 1000;     // 오른쪽은 전부 int 계산
        long fixed        = 24L * 60 * 60 * 1000 * 1000;    // 첫 수를 long으로
        System.out.println("④ 하루의 마이크로초: " + microsPerDay + "  →  고치면 " + fixed);

        // ⑤ 좁은 타입으로 바꾸면 위쪽 비트가 잘려요
        System.out.println("⑤ (byte) 200 = " + (byte) 200 + ",  (int) 3_000_000_000L = " + (int) 3_000_000_000L);

        // ⑥ 넘치면 예외를 내 주는 메서드 (☕8+)
        try {
            Math.addExact(max, 1);
        } catch (ArithmeticException e) {
            System.out.println("⑥ Math.addExact(MAX_VALUE, 1) → " + e);
        }

        // ⑦ 나눗셈도 넘칠 수 있어요
        System.out.println("⑦ MIN_VALUE / -1 = " + (Integer.MIN_VALUE / -1));

        // ⑧ 이진 탐색의 가운데 구하기
        int low = 1_500_000_000, high = 2_000_000_000;
        System.out.println("⑧ (low + high) / 2   = " + (low + high) / 2);
        System.out.println("   low + (high-low)/2 = " + (low + (high - low) / 2));
        System.out.println("   (low + high) >>> 1 = " + ((low + high) >>> 1));

        // ⑨ 해시값으로 칸 번호 정하기 — Math.abs의 함정
        String key = "polygenelubricants";          // hashCode()가 하필 MIN_VALUE인 문자열
        int h = key.hashCode();
        int slots = 3;
        System.out.println("⑨ hashCode = " + h);
        System.out.println("   Math.abs(h) % 3     = " + (Math.abs(h) % slots) + "   ← 음수 칸 번호!");
        System.out.println("   Math.floorMod(h, 3) = " + Math.floorMod(h, slots));
    }
}
