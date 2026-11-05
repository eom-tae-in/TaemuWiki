/**
 * 04-06 실습 — 상속까지 얽힌 초기화 순서
 *   java InitOrder.java
 */
public class InitOrder {
    static String log(String s) { System.out.println("  " + s); return s; }

    static class Parent {
        static String ps = log("1. Parent static 필드");
        static { log("2. Parent static 블록"); }
        String pf = log("5. Parent 인스턴스 필드");
        { log("6. Parent 인스턴스 블록"); }
        Parent() { log("7. Parent 생성자 본문"); }
    }

    static class Child extends Parent {
        static String cs = log("3. Child static 필드");
        static { log("4. Child static 블록"); }
        String cf = log("8. Child 인스턴스 필드");
        { log("9. Child 인스턴스 블록"); }
        Child() {
            super();                                  // 생략해도 컴파일러가 넣어 줌
            log("10. Child 생성자 본문");
        }
    }

    public static void main(String[] args) {
        System.out.println("첫 번째 new Child()");
        new Child();
        System.out.println("두 번째 new Child()");
        new Child();
    }
}
