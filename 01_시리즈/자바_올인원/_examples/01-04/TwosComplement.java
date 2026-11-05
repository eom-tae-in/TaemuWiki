/**
 * 01-04 실습 2 — 2의 보수를 눈으로 보기 (byte, 8비트)
 * 실행: java TwosComplement.java
 */
public class TwosComplement {
    static String bits(int v) {   // 아래 8비트를 "0000 0000" 모양으로
        String s = String.format("%8s", Integer.toBinaryString(v & 0xFF)).replace(' ', '0');
        return s.substring(0, 4) + " " + s.substring(4);
    }

    public static void main(String[] args) {
        // ① 원을 한 바퀴: 비트는 같아도 부호 없이 읽느냐, byte로 읽느냐에 따라 값이 달라요
        System.out.println("① 비트         부호 없이   byte(2의 보수)");
        for (int u : new int[]{0, 1, 2, 126, 127, 128, 129, 254, 255}) {
            System.out.printf("   %s   %6d   %8d%n", bits(u), u, (byte) u);
        }

        // ② 음수 만들기: 비트를 뒤집고(~) 1을 더하면 부호가 바뀌어요
        int x = 5;
        System.out.println("② 5        = " + bits(x));
        System.out.println("   뒤집기(~) = " + bits(~x) + "  (= " + (byte) ~x + ")");
        System.out.println("   +1        = " + bits(~x + 1) + "  (= " + (byte) (~x + 1) + ")");

        // ③ 맨 앞 자리의 자리값은 -128이에요
        int v = 0b1111_1011;   // -5의 비트
        int sum = -128 * ((v >> 7) & 1);
        StringBuilder sb = new StringBuilder("-128");
        int[] w = {64, 32, 16, 8, 4, 2, 1};
        for (int i = 0; i < 7; i++) {
            if (((v >> (6 - i)) & 1) == 1) { sum += w[i]; sb.append(" + ").append(w[i]); }
        }
        System.out.println("③ " + bits(v) + " = " + sb + " = " + sum);

        // ④ 더하기 회로는 하나: 5 + (-5)를 부호 없는 덧셈으로 하고 넘친 자리는 버려요
        int raw = 0b0000_0101 + 0b1111_1011;
        System.out.println("④ 0000 0101 + 1111 1011 = " + Integer.toBinaryString(raw)
                + " (9비트) → 아래 8비트만: " + bits(raw) + " = " + (byte) raw);

        // ⑤ 넓힐 때는 맨 앞 비트로 채워요 (부호 확장)
        byte neg = -54;
        System.out.println("⑤ byte -54        = " + bits(neg));
        System.out.println("   int로 넓히면     = " + Integer.toBinaryString(neg) + " (여전히 " + (int) neg + ")");
        System.out.println("   & 0xFF 하면     = " + Integer.toBinaryString(neg & 0xFF) + " (" + (neg & 0xFF) + ")");
    }
}
