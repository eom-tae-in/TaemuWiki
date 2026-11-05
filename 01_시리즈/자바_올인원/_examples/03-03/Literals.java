/**
 * 03-03 실습 — 리터럴: 숫자·문자·문자열을 코드에 직접 쓰는 법
 *   java Literals.java
 */
public class Literals {
    public static void main(String[] args) {
        // 1) 정수 리터럴: 진법 네 가지
        System.out.println("10진수 255      = " + 255);
        System.out.println("16진수 0xFF     = " + 0xFF);
        System.out.println("8진수  0377     = " + 0377);       // 0으로 시작하면 8진수!
        System.out.println("2진수  0b1111_1111 = " + 0b1111_1111);
        System.out.println("앞에 0 붙인 010 = " + 010 + "   ← 10이 아니라 8");

        // 2) 밑줄 구분자 (7+)
        long population = 51_700_000L;
        System.out.println("51_700_000L     = " + population);

        // 3) 접미사 L, F, D
        long big = 3_000_000_000L;        // L이 없으면 int 범위를 넘어 컴파일 오류
        float ratio = 0.5f;               // f가 없으면 double이라 컴파일 오류
        double d = 1e3;                   // 지수 표기 = 1000.0
        System.out.println("3_000_000_000L  = " + big + ", 0.5f = " + ratio + ", 1e3 = " + d);
        System.out.println("0x1.8p1         = " + 0x1.8p1 + "   (16진 실수: 1.5 × 2¹)");
        System.out.println("int 최솟값       = " + -2147483648 + "   (2147483648만 쓰면 오류)");

        // 4) 문자 리터럴
        char a = 'A', ga = '가', tab = '\t', quote = '\'', uni = 'A';
        System.out.println("문자: " + a + ga + "[" + tab + "]" + quote + uni);

        // 5) 문자열 리터럴과 이스케이프
        System.out.println("줄바꿈\\n, 따옴표\\\", 역슬래시\\\\ → \"자바\"\\경로");

        // 6) 텍스트 블록 (15+)
        String json = """
            {
              "name": "태인",
              "lang": "자바"
            }
            """;
        System.out.print(json);
        String oneLine = """
            한 줄로 \
            이어져요""";
        System.out.println(oneLine);
        String keep = """
            끝 공백 유지:\s
            """;
        System.out.println("[" + keep.replace("\n", "⏎") + "]");

        // 7) 같은 문자열 리터럴은 같은 객체 (07-02)
        String s1 = "java", s2 = "java";
        System.out.println("\"java\" == \"java\" → " + (s1 == s2));
    }
}
