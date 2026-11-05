/**
 * 03-02 실습 — 기본형 8가지의 크기·범위·기본값
 *   java Primitives.java
 */
public class Primitives {
    // 필드는 기본값이 자동으로 들어가요 (03-01)
    static byte b; static short s; static int i; static long l;
    static float f; static double d; static char c; static boolean z;

    public static void main(String[] args) {
        System.out.printf("%-8s %3s %22s %22s  기본값%n", "타입", "비트", "최솟값", "최댓값");
        System.out.printf("%-8s %3d %22d %22d  %s%n", "byte", Byte.SIZE, Byte.MIN_VALUE, Byte.MAX_VALUE, b);
        System.out.printf("%-8s %3d %22d %22d  %s%n", "short", Short.SIZE, Short.MIN_VALUE, Short.MAX_VALUE, s);
        System.out.printf("%-8s %3d %22d %22d  %s%n", "int", Integer.SIZE, Integer.MIN_VALUE, Integer.MAX_VALUE, i);
        System.out.printf("%-8s %3d %22d %22d  %s%n", "long", Long.SIZE, Long.MIN_VALUE, Long.MAX_VALUE, l);
        System.out.printf("%-8s %3d %22s %22s  %s%n", "float", Float.SIZE, -Float.MAX_VALUE, Float.MAX_VALUE, f);
        System.out.printf("%-8s %3d %22s %22s  %s%n", "double", Double.SIZE, -Double.MAX_VALUE, Double.MAX_VALUE, d);
        System.out.printf("%-8s %3d %22d %22d  '\\u%04x' (보이지 않는 문자)%n", "char", Character.SIZE,
                (int) Character.MIN_VALUE, (int) Character.MAX_VALUE, (int) c);
        System.out.printf("%-8s %3s %22s %22s  %s%n", "boolean", "?", "false", "true", z);

        System.out.println();
        System.out.println("Float.MIN_VALUE   = " + Float.MIN_VALUE + "   ← 가장 작은 '음수'가 아니라 가장 작은 '양수'!");
        System.out.println("Integer.MIN_VALUE = " + Integer.MIN_VALUE);

        byte small = 127;
        small++;                                   // 넘치면 반대편 끝으로 (01-04)
        System.out.println("byte 127 + 1     = " + small);
        byte raw = (byte) 0xFF;                    // 파일에서 읽은 바이트 0xFF
        System.out.println("(byte) 0xFF       = " + raw + ", & 0xFF 하면 " + (raw & 0xFF));
        char ch = 'A';
        System.out.println("'A' + 1           = " + (ch + 1) + "   (char + int → int)");
        System.out.println("(char) ('A' + 1)  = " + (char) (ch + 1));
    }
}
