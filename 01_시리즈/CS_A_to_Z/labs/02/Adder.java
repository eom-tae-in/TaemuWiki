/** 논리 게이트만으로 8비트 덧셈기를 만든다. +, - 연산자는 답을 검사할 때만 쓴다. */
public class Adder {
    // region gates
    static int and(int a, int b) { return a & b; }
    static int or(int a, int b)  { return a | b; }
    static int xor(int a, int b) { return a ^ b; }

    /** 전가산기: 두 비트와 올라온 자리올림을 받아 {합, 새 자리올림}을 낸다. */
    static int[] fullAdder(int a, int b, int carryIn) {
        int half = xor(a, b);
        int sum = xor(half, carryIn);
        int carryOut = or(and(a, b), and(half, carryIn));
        return new int[]{sum, carryOut};
    }
    // endregion

    static int add8(int x, int y, boolean show) {
        int carry = 0, result = 0;
        for (int i = 0; i < 8; i++) {
            int a = (x >> i) & 1, b = (y >> i) & 1, in = carry;
            int[] r = fullAdder(a, b, in);
            result |= r[0] << i; carry = r[1];
            if (show) System.out.printf("  자리 %d: %d + %d + 올림 %d → 합 %d, 새 올림 %d%n", i, a, b, in, r[0], r[1]);
        }
        return result; // 마지막 올림은 버린다
    }
    static String bits(int v) { return String.format("%8s", Integer.toBinaryString(v & 0xFF)).replace(' ', '0'); }

    public static void main(String[] args) {
        System.out.println("3 + 6 을 자리마다 따라가기");
        int r = add8(3, 6, true);
        System.out.println("결과 " + bits(r) + " = " + (byte) r);
        System.out.println("5 + (-5): " + bits(5) + " + " + bits(-5) + " = " + bits(add8(5, -5, false)));
        System.out.println("127 + 1 : " + bits(127) + " + " + bits(1) + " = " + bits(add8(127, 1, false)) + " = " + (byte) add8(127, 1, false));
        int wrong = 0;
        for (int x = 0; x < 256; x++) for (int y = 0; y < 256; y++) if ((byte) add8(x, y, false) != (byte) (x + y)) wrong++;
        System.out.println("가능한 입력 65536쌍을 모두 비교: 틀린 것 " + wrong + "개");
    }
}
