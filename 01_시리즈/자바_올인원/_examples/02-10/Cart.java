/**
 * 02-10 실습 — 디버거로 버그 잡기
 *   기대: 평균 단가 = 666.67원 쯤   실제: 666.0원   왜일까?
 *
 *   IntelliJ: average 메서드의 return 줄 왼쪽(거터)을 클릭해 브레이크포인트 → 🐞 Debug
 *   명령줄:   javac -g -d out Cart.java && jdb -classpath out Cart
 */
public class Cart {
    record Item(String name, int price, int qty) {}

    public static void main(String[] args) {
        Item[] items = {
            new Item("연필", 500, 3),
            new Item("공책", 1200, 2),
            new Item("지우개", 300, 1),
        };
        int total = total(items);
        double avg = average(items);
        System.out.println("합계 = " + total + "원, 평균 단가 = " + avg + "원");
    }

    static int total(Item[] items) {
        int sum = 0;
        for (Item item : items) {
            sum += subtotal(item);
        }
        return sum;
    }

    static int subtotal(Item item) {
        return item.price() * item.qty();
    }

    static double average(Item[] items) {
        int sum = 0;
        for (Item item : items) {
            sum += item.price();
        }
        return sum / items.length;   // 🐞 여기에 브레이크포인트
    }
}
