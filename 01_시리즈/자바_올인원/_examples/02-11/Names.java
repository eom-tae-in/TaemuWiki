/**
 * 02-11 실습 — 자바가 허락하는 이름, 허락하지 않는 이름
 *   javac Names.java && java Names
 *   (주석 처리한 줄의 // 를 지우고 컴파일해 보면 오류 메시지를 볼 수 있어요)
 */
public class Names {
    public static void main(String[] args) {
        int 가격 = 1000;            // ✅ 한글도 문자라서 OK (하지만 팀 규칙상 거의 안 써요)
        int $count = 1;             // ✅ 문법상 OK, 하지만 $는 컴파일러가 만드는 이름용(Life$Item)
        int _total = 2;             // ✅ 밑줄로 시작해도 OK (자바 관례는 아니에요)
        var var = 3;                // ✅ var는 "문맥 키워드"라 변수 이름으로도 써져요(쓰지 마세요)
        int record = 4;             // ✅ record도 문맥 키워드
        int count = 5, Count = 6;   // ✅ 대소문자가 다르면 다른 이름
        // int 1st = 1;             // ❌ 숫자로 시작
        // int class = 1;           // ❌ 예약어
        // int my-name = 1;         // ❌ -는 빼기 연산자
        // int goto = 1;            // ❌ goto는 쓰지 않지만 예약어
        System.out.println(가격 + $count + _total + var + record + count + Count);
    }
}
