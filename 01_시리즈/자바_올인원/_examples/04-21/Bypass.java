import java.util.HashMap;

/**
 * 04-21 🔬 — 부모가 나중에 추가한 메서드가 자식의 검사를 우회한다 (JDK 8의 HashMap 새 메서드들)
 *   java Bypass.java
 */
public class Bypass {
    // "값은 항상 0 이상" 규칙을 put 재정의로 지키려 한 클래스 (JDK 7 시절 코드라고 상상)
    static class StockMap extends HashMap<String, Integer> {
        @Override public Integer put(String item, Integer qty) {
            if (qty < 0) throw new IllegalArgumentException("재고는 음수 불가: " + qty);
            return super.put(item, qty);
        }
    }

    public static void main(String[] args) {
        StockMap stock = new StockMap();
        stock.put("사과", 3);
        try { stock.put("사과", -5); } catch (IllegalArgumentException e) { System.out.println("put(-5) → " + e.getMessage()); }
        stock.merge("사과", -10, Integer::sum);                    // JDK 8에 생긴 메서드: put을 안 거침
        stock.compute("배", (k, v) -> -7);
        stock.putIfAbsent("귤", -1);
        System.out.println("merge·compute·putIfAbsent 뒤: " + stock + "   ← 규칙이 깨짐");
    }
}
