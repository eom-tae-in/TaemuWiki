/**
 * 03-17 실습 — var: 컴파일러가 오른쪽을 보고 타입을 정해요
 *   java VarDemo.java
 */
import java.util.*;

public class VarDemo {
    static String typeOf(Object o) { return o == null ? "null" : o.getClass().getSimpleName(); }

    public static void main(String[] args) {
        var count = 10;                    // int
        var big = 10L;                     // long
        var ratio = 0.5;                   // double
        var letter = 'A';                  // char (int가 아니에요)
        var name = "자바";                  // String
        var scores = new int[] {90, 80};   // int[]
        System.out.println(typeOf(count) + " " + typeOf(big) + " " + typeOf(ratio) + " " + typeOf(letter) + " " + typeOf(name) + " " + typeOf(scores));
        System.out.println("letter + 1 = " + (letter + 1) + "   (char가 맞아요)");

        var list = new ArrayList<String>();      // ArrayList<String> (List가 아니라 ArrayList!)
        list.add("a");
        // list = new LinkedList<String>();      // ❌ incompatible types: LinkedList cannot be converted to ArrayList
        var oops = new ArrayList<>();            // 다이아몬드 + var → ArrayList<Object>
        oops.add(1); oops.add("섞여요");
        System.out.println("new ArrayList<>()에 var → 원소 " + oops);

        var map = new HashMap<String, List<Integer>>();   // 긴 타입 이름을 줄일 때
        map.computeIfAbsent("짝수", k -> new ArrayList<>()).add(2);
        for (var e : map.entrySet()) {           // 향상된 for에서도
            System.out.println(e.getKey() + " → " + e.getValue());
        }

        // 이름 없는 타입(익명 클래스)도 담을 수 있어요
        var counter = new Object() {
            int hits = 0;
            void hit() { hits++; }
        };
        counter.hit(); counter.hit();
        System.out.println("익명 클래스의 필드 hits = " + counter.hits + "  ← Object 타입 변수였다면 접근 불가");

        var var = "var도 변수 이름이 돼요";       // var는 키워드가 아니라 '예약된 타입 이름'
        System.out.println(var);
    }
}
