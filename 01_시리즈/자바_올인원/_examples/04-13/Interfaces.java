import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.RandomAccess;

/**
 * 04-13 실습 — 인터페이스: 약속, 다중 구현, default·static·private 메서드, 충돌 규칙, 마커
 *   java Interfaces.java
 */
public class Interfaces {
    interface Printer {
        int MAX_PAGES = 100;                          // = public static final (상수)
        void print(String doc);                        // = public abstract
        default String status() { return "프린터 준비됨" + suffix(); }   // 8+: 기본 구현
        private String suffix() { return " ✓"; }       // 9+: default끼리 공유하는 도우미
        static Printer console() { return doc -> System.out.println("  [인쇄] " + doc); }  // 8+: 팩터리
    }
    interface Scanner {
        String scan();
        default String status() { return "스캐너 준비됨"; }
    }

    // 두 인터페이스의 default가 부딪힘 → 직접 정해야 함
    static class Copier implements Printer, Scanner {
        @Override public void print(String doc) { System.out.println("  [복사기 인쇄] " + doc); }
        @Override public String scan() { return "스캔한 문서"; }
        @Override public String status() {            // 안 쓰면 컴파일 오류
            return Printer.super.status() + " / " + Scanner.super.status();
        }
        void copy() { print(scan()); }
    }

    // 클래스가 이긴다: 부모 클래스의 메서드 > 인터페이스 default
    static class OldDevice { public String status() { return "구형 장치(클래스의 메서드)"; } }
    static class Hybrid extends OldDevice implements Scanner {
        @Override public String scan() { return "?"; }
    }

    public static void main(String[] args) {
        Copier c = new Copier();
        c.copy();
        System.out.println("  " + c.status());
        Printer p = c;  Scanner s = c;                 // 한 객체, 두 가지 약속(타입)
        System.out.println("  Printer로 보기: " + (p instanceof Printer) + ", Scanner로 보기: " + (s instanceof Scanner));
        Printer.console().print("람다로 만든 프린터");
        System.out.println("  Printer.MAX_PAGES = " + Printer.MAX_PAGES);
        System.out.println("  Hybrid.status() → " + new Hybrid().status());

        List<Integer> al = new ArrayList<>(), ll = new LinkedList<>();
        System.out.println("  ArrayList는 RandomAccess? " + (al instanceof RandomAccess)
                + ", LinkedList는? " + (ll instanceof RandomAccess) + "   ← 마커 인터페이스");
    }
}
