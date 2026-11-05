/**
 * 03-06 실습 — 비트 연산과 시프트
 *   java Bits.java
 */
import java.util.HexFormat;

public class Bits {
    static String b8(int x)  { return String.format("%8s", Integer.toBinaryString(x & 0xFF)).replace(' ', '0'); }
    static String b32(int x) { return String.format("%32s", Integer.toBinaryString(x)).replace(' ', '0'); }

    public static void main(String[] args) {
        int a = 0b1100, b = 0b1010;
        System.out.println("a     = " + b8(a) + "\nb     = " + b8(b));
        System.out.println("a & b = " + b8(a & b) + "  (둘 다 1)");
        System.out.println("a | b = " + b8(a | b) + "  (하나라도 1)");
        System.out.println("a ^ b = " + b8(a ^ b) + "  (서로 다르면 1)");
        System.out.println("~a    = " + b32(~a) + " = " + ~a);

        // 시프트
        System.out.println("\n5 << 3 = " + (5 << 3) + "   (× 2³)");
        System.out.println("-7 >> 1 = " + (-7 >> 1) + ",  -7 / 2 = " + (-7 / 2) + "   (>>는 내림, /는 0 쪽 버림)");
        System.out.println("-8 >>  1 = " + b32(-8 >> 1) + " = " + (-8 >> 1));
        System.out.println("-8 >>> 1 = " + b32(-8 >>> 1) + " = " + (-8 >>> 1));
        System.out.println("1 << 32 = " + (1 << 32) + ", 1 << 33 = " + (1 << 33) + ", 1L << 32 = " + (1L << 32));
        byte neg = -16;
        neg >>>= 2;                                // byte → int로 승격 → >>> → 다시 byte로 자름
        System.out.println("byte -16 >>>= 2 → " + neg + "   (부호 없는 시프트가 안 먹힌 것처럼 보여요)");

        // 마스킹과 플래그
        final int READ = 1, WRITE = 1 << 1, EXEC = 1 << 2;   // 001, 010, 100
        int perm = READ | WRITE;                   // 켜기
        System.out.println("\nperm = " + b8(perm) + ", 쓰기 가능? " + ((perm & WRITE) != 0));
        perm &= ~WRITE;                            // 끄기
        perm ^= EXEC;                              // 뒤집기
        System.out.println("쓰기 끄고 실행 뒤집기 → " + b8(perm) + ", 쓰기 가능? " + ((perm & WRITE) != 0));
        int color = 0xFF3366CC;                    // ARGB
        System.out.printf("ARGB 0x%08X → A=%d R=%d G=%d B=%d%n", color,
                (color >>> 24), (color >> 16) & 0xFF, (color >> 8) & 0xFF, color & 0xFF);

        // 비트 기법
        System.out.println("\n-3은 짝수? " + ((-3 & 1) == 0) + ", -3 % 2 = " + (-3 % 2));
        int n = 64;
        System.out.println("64는 2의 거듭제곱? " + (n > 0 && (n & (n - 1)) == 0));
        System.out.println("bitCount(255) = " + Integer.bitCount(255) + ", numberOfTrailingZeros(64) = " + Integer.numberOfTrailingZeros(64)
                + ", highestOneBit(100) = " + Integer.highestOneBit(100));
        int low = 2_000_000_000, high = 2_100_000_000;
        System.out.println("(low + high) / 2 = " + (low + high) / 2 + ",  (low + high) >>> 1 = " + ((low + high) >>> 1));

        // 부호 없는 정수 API (8+)
        int u = -1;
        System.out.println("\n-1을 부호 없이 → " + Integer.toUnsignedString(u) + ", toUnsignedLong = " + Integer.toUnsignedLong(u));
        System.out.println("compareUnsigned(-1, 1) = " + Integer.compareUnsigned(-1, 1) + "  (부호 없이 보면 -1이 더 큼)");
        byte raw = (byte) 0x9C;
        System.out.println("byte 0x9C: 그냥 = " + raw + ", Byte.toUnsignedInt = " + Byte.toUnsignedInt(raw));

        // 바이트 → 16진수 문자열의 함정
        byte[] data = { (byte) 0x9C, 0x0A, 0x7F };
        StringBuilder bad = new StringBuilder();
        for (byte x : data) bad.append(Integer.toHexString(x));
        System.out.println("\ntoHexString 이어 붙이기 = " + bad + "   ← 부호 확장 + 앞자리 0 사라짐");
        System.out.println("HexFormat (17+)        = " + HexFormat.of().formatHex(data));
    }
}
