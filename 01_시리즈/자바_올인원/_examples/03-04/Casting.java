/**
 * 03-04 실습 — 형변환: 넓히기, 좁히기, 수치 승격
 *   java Casting.java
 */
public class Casting {
    public static void main(String[] args) {
        // 1) 넓히기(자동) — 값은 그대로... 대부분은
        int i = 123_456_789;
        long l = i;
        float f = i;                              // int → float는 자동이지만 정밀도 손실!
        double d = i;
        System.out.println("int " + i + " → long " + l + ", float " + f + " (" + (long) f + "), double " + d);

        // 2) 좁히기(명시적 캐스팅)
        System.out.println("(int) 3.99      = " + (int) 3.99);
        System.out.println("(int) -3.99     = " + (int) -3.99 + "   (0 쪽으로 버림)");
        System.out.println("(byte) 200      = " + (byte) 200 + "   (아래 8비트만 남김)");
        System.out.println("(short) 40000   = " + (short) 40000);
        System.out.println("(char) -1       = " + (int) (char) -1);
        System.out.println("(int) 1e20      = " + (int) 1e20 + "   (실수→정수는 끝값에서 멈춤)");
        System.out.println("(int) NaN       = " + (int) Double.NaN);
        System.out.println("(byte) 300.0    = " + (byte) 300.0 + "   (double→int 300 → byte 44)");
        System.out.println("Math.round(2.5) = " + Math.round(2.5) + ", Math.round(-2.5) = " + Math.round(-2.5));

        // 3) 수치 승격 — byte + byte = int
        byte a = 10, b = 20;
        // byte c = a + b;                        // ❌ possible lossy conversion from int to byte
        byte c = (byte) (a + b);
        byte big = (byte) (100 + 100);
        System.out.println("(byte)(10 + 20) = " + c + ", (byte)(100 + 100) = " + big);

        // 4) 복합 대입은 몰래 캐스팅해요
        byte s = 10;
        s += 300;                                 // s = (byte)(s + 300)
        int n = 0;
        n += 3.7;                                 // n = (int)(n + 3.7)
        System.out.println("byte 10 += 300  = " + s + ", int 0 += 3.7 = " + n);

        // 5) 상수라면 좁히기도 자동
        final int SMALL = 100;
        byte ok = SMALL;                          // ✅ 컴파일 타임 상수이고 범위 안
        System.out.println("final int 100 → byte " + ok);

        // 6) 삼항 연산자와 승격
        char x = 'X';
        int zero = 0;
        System.out.println("true ? x : 0     → " + (true ? x : 0));
        System.out.println("false ? zero : x → " + (false ? zero : x));
        Object o = true ? 1 : 2.0;
        System.out.println("true ? 1 : 2.0   → " + o + " (" + o.getClass().getSimpleName() + ")");

        // 7) 안전한 좁히기 (8+)
        try {
            Math.toIntExact(3_000_000_000L);
        } catch (ArithmeticException e) {
            System.out.println("Math.toIntExact(30억) → " + e.getMessage());
        }
    }
}
