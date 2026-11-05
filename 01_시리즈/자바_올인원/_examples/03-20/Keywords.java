/**
 * 03-20 실습 — 문맥 키워드는 "자리에 따라" 키워드예요
 *   java Keywords.java
 *   (아래 주석 처리한 줄을 풀면 어떤 오류가 나는지 확인해 보세요)
 */
public class Keywords {
    static int record(int x) { return x * 2; }       // record라는 메서드 이름 OK
    static void yield(int x) { System.out.println("yield(" + x + ")"); }

    public static void main(String[] args) {
        int var = 1, record = 2, sealed = 3, permits = 4, when = 5, module = 6;   // 변수 이름 OK
        System.out.println(var + record + sealed + permits + when + module);
        System.out.println(record(21));
        Keywords.yield(7);                            // ✅ 이름을 붙여서 부르면 OK
        // yield(7);                                  // ❌ yield outside of switch expression
        int π = 3, café = 2;                          // 유니코드 글자도 식별자
        System.out.println(π + café);
        // int 😀 = 1;                                // ❌ illegal character (이모지는 글자가 아니에요)
        // class var {}                              // ❌ 'var' not allowed here
        // int goto = 1;                             // ❌ 쓰지 않지만 예약어
        // int _ = 1; System.out.println(_);         // ❌ underscore not allowed here (_는 값을 읽을 수 없음)
        System.out.println(Character.isJavaIdentifierStart('가') + " " + Character.isJavaIdentifierStart('$')
                + " " + Character.isJavaIdentifierStart('1') + " " + Character.isJavaIdentifierPart('1'));
    }
}
