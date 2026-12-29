/** 클래스가 언제 초기화되는지 봐요. */
public class Init {
    static class Limits {
        static final int MAX = 20;                         // 컴파일할 때 값이 정해지는 상수
        static final Integer WAIT = Integer.valueOf(2);    // 실행해야 값이 정해짐
        static { System.out.println("    Limits 초기화"); }
    }
    static class Parent { static { System.out.println("    Parent 초기화"); } }
    static class Child extends Parent { static { System.out.println("    Child 초기화"); } }
    static class Broken { static final int N = Integer.parseInt("스무개"); }

    public static void main(String[] args) {
        System.out.println("[1] 상수 MAX 읽기");        System.out.println("    " + Limits.MAX);
        System.out.println("[2] 배열만 만들기");         System.out.println("    길이 " + new Limits[3].length);
        System.out.println("[3] 상수가 아닌 WAIT 읽기");  System.out.println("    " + Limits.WAIT);
        System.out.println("[4] 자식 만들기");           new Child(); new Child();
        System.out.println("[5] 초기화에 실패하는 클래스를 두 번 쓰기");
        for (int i = 0; i < 2; i++)
            try { System.out.println(Broken.N); } catch (Throwable t) { System.out.println("    " + t.getClass().getSimpleName()); }
    }
}
