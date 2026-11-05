/**
 * 04-02 실습 — 클래스와 객체, 참조 변수
 *   javac -d out Point.java ClassObject.java && java -cp out ClassObject
 */
public class ClassObject {
    public static void main(String[] args) {
        Point p = new Point(3, 4);
        Point q = new Point(3, 4);           // 필드 값이 같은 두 번째 객체
        Point r = p;                         // 같은 객체를 가리키는 두 번째 변수

        System.out.println("p.distance() = " + p.distance());
        System.out.println("p == q → " + (p == q) + "  (값이 같아도 다른 객체)");
        System.out.println("p == r → " + (p == r) + "   (같은 객체)");
        r.x = 30;                            // r로 고치면
        System.out.println("r.x = 30 후 p.x = " + p.x);
        System.out.println("p.toString() = " + p + "   ← 클래스이름@해시(재정의 전)");
        System.out.println("p.getClass() = " + p.getClass().getName());

        Point none = null;                   // 아무 객체도 안 가리킴
        try {
            none.distance();
        } catch (NullPointerException e) {
            System.out.println("null로 메서드 호출 → " + e.getMessage());
        }
    }
}
