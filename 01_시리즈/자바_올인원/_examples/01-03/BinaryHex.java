import java.util.HexFormat;

/**
 * 01-03 실습 1 — 2진수·16진수 놀이터
 * 실행: java BinaryHex.java
 */
public class BinaryHex {
    public static void main(String[] args) {
        // ① 같은 수, 세 가지 표기 (자바 리터럴)
        int a = 202;          // 10진수
        int b = 0b1100_1010;  // 2진수 (☕7+), 밑줄은 읽기 좋게 끊는 표시
        int c = 0xCA;         // 16진수
        System.out.println("① " + a + " " + b + " " + c + " → 모두 같은가? " + (a == b && b == c));

        // ② 다른 진법으로 보여주기
        System.out.println("② 2진수: " + Integer.toBinaryString(202)
                + ", 16진수: " + Integer.toHexString(202)
                + ", 8진수: " + Integer.toOctalString(202));

        // ③ 문자열 → 수 (진법 지정)
        System.out.println("③ " + Integer.parseInt("11001010", 2) + " "
                + Integer.parseInt("CA", 16) + " " + Integer.parseInt("312", 8));

        // ④ 자릿수를 맞춰 보여주기
        System.out.println("④ " + String.format("%8s", Integer.toBinaryString(5)).replace(' ', '0')
                + "  " + String.format("%02X %04X %08X", 10, 255, 202));

        // ⑤ 0으로 시작하면 8진수! (함정)
        int x = 010;
        System.out.println("⑤ 010 = " + x);

        // ⑥ 0 ~ F 표: 16진수 한 글자 = 2진수 네 자리
        for (int row = 0; row < 2; row++) {
            StringBuilder sb = new StringBuilder("⑥ ");
            for (int i = row * 8; i < row * 8 + 8; i++) {
                String bits = String.format("%4s", Integer.toBinaryString(i)).replace(' ', '0');
                sb.append(String.format("%X=%s  ", i, bits));
            }
            System.out.println(sb.toString().trim());
        }

        // ⑦ n비트로 만들 수 있는 경우의 수
        for (int n : new int[]{1, 4, 8, 16, 32, 64}) {
            System.out.println("⑦ " + n + "비트 → " + java.math.BigInteger.TWO.pow(n) + "가지");
        }

        // ⑧ 바이트 배열 ↔ 16진수 문자열 (☕17+ HexFormat)
        HexFormat hex = HexFormat.of();
        byte[] magic = hex.parseHex("cafebabe");
        System.out.println("⑧ " + magic.length + "바이트, 다시 문자열로: " + hex.formatHex(magic)
                + ", 띄어서: " + HexFormat.ofDelimiter(" ").formatHex(magic));

        // ⑨ 자바의 byte는 부호가 있어요 (-128 ~ 127)
        byte first = magic[0];                       // 0xCA
        System.out.println("⑨ byte로 읽으면 " + first
                + ", 0~255로 보려면 " + (first & 0xFF) + " 또는 " + Byte.toUnsignedInt(first));

        // ⑩ 음수의 2진수는? (다음 다음 노트 01-04 예고)
        System.out.println("⑩ -1의 2진수: " + Integer.toBinaryString(-1));
    }
}
