/**
 * 02-08 실습 — 자바 프로그램의 일생을 로그로 지켜보기
 *
 *   javac -d out Life.java
 *   java -Xmx64m -Xlog:class+load=info,gc=info:stdout:uptime -XX:+PrintCompilation -cp out Life | grep -E "Life|GC\(|Pause"
 */
public class Life {
    static int calls = 0;                        // static 필드 — 클래스에 하나

    record Item(String name, int price) {}      // 작은 객체를 만들어 볼 레코드

    public static void main(String[] args) {
        long total = 0;                          // 지역 변수 — main의 스택 프레임에
        for (int i = 0; i < 300_000; i++) {
            Item item = new Item("item" + i, i % 100);   // 객체 — 힙에
            total += price(item);                         // 호출할 때마다 새 프레임
        }                                        // item은 한 바퀴만 쓰이고 버려져요(쓰레기)
        System.out.println("합계 = " + total + ", price() 호출 = " + calls + "번");
    }

    static int price(Item item) {
        calls++;
        return item.price();
    }
}
