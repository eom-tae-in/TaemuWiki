/**
 * 03-05 실습 — 연산자의 함정 모음
 *   java Operators.java
 */
public class Operators {
    static int calls = 0;
    static boolean check(String name, boolean result) {
        calls++;
        System.out.println("  → " + name + " 평가됨");
        return result;
    }

    public static void main(String[] args) {
        // 1) 정수 나눗셈과 나머지
        System.out.println("7 / 2 = " + 7 / 2 + ", -7 / 2 = " + -7 / 2);
        System.out.println("7 % 3 = " + 7 % 3 + ", -7 % 3 = " + -7 % 3 + ", 7 % -3 = " + 7 % -3);
        System.out.println("Math.floorMod(-7, 3) = " + Math.floorMod(-7, 3));
        System.out.println("5.5 % 2 = " + 5.5 % 2);

        // 2) 문자열 연결은 왼쪽부터
        System.out.println(1 + 2 + "3");
        System.out.println("1" + 2 + 3);
        System.out.println('a' + 'b' + "c");
        System.out.println("합: " + 1 + 2 + ", 괄호: " + (1 + 2));

        // 3) 단락 평가
        System.out.println("false && check(B):");
        boolean r1 = false && check("B", true);
        System.out.println("false & check(B):");
        boolean r2 = false & check("B", true);
        System.out.println("true || check(C):");
        boolean r3 = true || check("C", true);
        String s = null;
        System.out.println("s != null && s.length() > 0 → " + (s != null && s.length() > 0));

        // 4) ++ / --
        int i = 5;
        int a = i++;            // a = 5, i = 6
        int b = ++i;            // i = 7, b = 7
        System.out.println("a = " + a + ", b = " + b + ", i = " + i);
        int k = 1;
        k = k++;                // !
        System.out.println("k = k++ 후 k = " + k);
        int j = 1;
        j = j++ + j++;          // 1 + 2
        System.out.println("j = j++ + j++ 후 j = " + j);

        // 5) 비교와 승격
        System.out.println("'a' == 97 → " + ('a' == 97) + ", 10 == 10.0 → " + (10 == 10.0));
        System.out.println("0.1 + 0.2 == 0.3 → " + (0.1 + 0.2 == 0.3));

        // 6) 우선순위 함정
        int flags = 0b0110, MASK = 0b0100;
        System.out.println("(flags & MASK) != 0 → " + ((flags & MASK) != 0));
        // System.out.println(flags & MASK != 0);   // ❌ & 보다 != 가 먼저 → int & boolean
        int x = 2 + 3 * 4;      // 14
        int y = (2 + 3) * 4;    // 20
        System.out.println("2 + 3 * 4 = " + x + ", (2 + 3) * 4 = " + y);
        int p, q;
        p = q = 7;              // 오른쪽부터
        System.out.println("p = q = 7 → p = " + p + ", q = " + q);

        // 7) 삼항 연산자
        int score = 85;
        String grade = score >= 90 ? "A" : score >= 80 ? "B" : "C";
        System.out.println("85점 → " + grade);
    }
}
