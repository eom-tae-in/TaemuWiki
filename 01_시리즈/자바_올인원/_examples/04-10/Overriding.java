import java.util.HashSet;
import java.util.Set;

/**
 * 04-10 실습 — 재정의(오버라이딩) vs 숨김(하이딩), @Override가 잡아 주는 실수
 *   java Overriding.java
 */
public class Overriding {
    static class Parent {
        String name = "부모 필드";
        static String kind() { return "Parent.kind (static)"; }
        String greet() { return "Parent.greet"; }
        Parent copy() { return new Parent(); }
    }
    static class Child extends Parent {
        String name = "자식 필드";                          // 필드 숨김
        static String kind() { return "Child.kind (static)"; }   // static 메서드 숨김
        @Override String greet() { return "Child.greet"; }       // 재정의
        @Override Child copy() { return new Child(); }           // 공변 반환: Parent → Child
    }

    // @Override 없이 equals를 "잘못" 만든 경우
    static class BadPoint {
        final int x, y;
        BadPoint(int x, int y) { this.x = x; this.y = y; }
        public boolean equals(BadPoint o) { return o != null && x == o.x && y == o.y; }   // 오버로딩일 뿐!
        @Override public int hashCode() { return 31 * x + y; }
    }

    public static void main(String[] args) {
        Parent p = new Child();                 // 변수 타입 Parent, 객체 타입 Child
        System.out.println("p.greet()  → " + p.greet() + "   (메서드: 객체 타입 기준)");
        System.out.println("p.name     → " + p.name + "    (필드: 변수 타입 기준)");
        System.out.println("((Child) p).name → " + ((Child) p).name);
        System.out.println("p.kind()   → " + p.kind() + "   (static: 변수 타입 기준)");
        Child c = new Child().copy();           // 캐스팅 없이 Child로 받음
        System.out.println("new Child().copy() 타입 → " + c.getClass().getSimpleName());

        Set<BadPoint> set = new HashSet<>();
        set.add(new BadPoint(1, 2));
        System.out.println("BadPoint(1,2).equals(BadPoint(1,2)) → " + new BadPoint(1, 2).equals(new BadPoint(1, 2)));
        System.out.println("set.contains(BadPoint(1,2))           → " + set.contains(new BadPoint(1, 2)) + "  ← HashSet은 equals(Object)를 부름!");
    }
}
