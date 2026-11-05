import java.util.ArrayList;
import java.util.List;

/**
 * 04-06 실습 — 초기화 순서가 만드는 퍼즐들
 *   java Puzzles.java
 */
public class Puzzles {
    static String log(String s) { System.out.println("    " + s); return s; }

    // 퍼즐 1: static 필드는 "쓴 순서대로"
    static class Singleton {
        static final Singleton INSTANCE = new Singleton();   // ← 이 줄이 먼저 실행됨
        static int base = 100;
        final int value;
        Singleton() { value = base + 1; }
    }

    // 퍼즐 2: 앞에서 뒤의 static 필드를 메서드로 몰래 읽기
    static class Forward {
        static int a = getB() + 1;       // static int a = b + 1; 은 컴파일 오류(illegal forward reference)
        static int b = 10;
        static int getB() { return b; }
    }

    // 퍼즐 3: 부모 생성자가 부른 재정의 메서드가 본 자식 필드
    static class Base {
        Base() { System.out.println("    " + getClass().getSimpleName() + ": 부모 생성자에서 본 name = " + name()); }
        String name() { return "base"; }
    }
    static class ConstName extends Base {
        final String name = "상수";                        // 상수 변수 → 값이 코드에 박힘
        @Override String name() { return name; }
    }
    static class RuntimeName extends Base {
        final String name = String.valueOf("실행 중 계산");  // 상수가 아님
        @Override String name() { return name; }
    }

    // 퍼즐 4: this(...) 연쇄에서 인스턴스 블록은 몇 번?
    static class Chain {
        { log("인스턴스 블록"); }
        Chain()      { this(0); log("Chain() 본문"); }
        Chain(int x) { log("Chain(int) 본문"); }
    }

    public static void main(String[] args) {
        System.out.println("퍼즐 1) Singleton.INSTANCE.value = " + Singleton.INSTANCE.value + "  (101이 아님!)");
        System.out.println("퍼즐 2) Forward.a = " + Forward.a + "  (11이 아님!)");
        System.out.println("퍼즐 3)");
        new ConstName();
        new RuntimeName();
        System.out.println("퍼즐 4) new Chain()");
        new Chain();
        List<String> dbl = new ArrayList<>() {{ add("a"); add("b"); }};   // 이중 중괄호 초기화
        System.out.println("이중 중괄호 리스트의 클래스 = " + dbl.getClass().getName() + " (익명 하위 클래스!)");
    }
}
