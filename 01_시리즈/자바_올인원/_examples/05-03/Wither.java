/** record에서 값 하나만 바꾼 새 record 만들기: withX 메서드 */
public class Wither {
    record Order(String id, int qty, String memo) {
        Order { if (qty <= 0) throw new IllegalArgumentException("수량은 1 이상: " + qty); }
        Order withQty(int newQty) { return new Order(id, newQty, memo); }      // 나머지는 그대로 넘긴다
    }

    public static void main(String[] args) {
        Order o = new Order("A-17", 1, "문 앞에");
        System.out.println(o.withQty(3) + "  원본 " + o);
        try { o.withQty(0); } catch (IllegalArgumentException e) { System.out.println("withQty(0) → " + e.getMessage()); }
    }
}
