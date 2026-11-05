/**
 * 04-04 실습 — 생성자, 생성자 체이닝 this(...), this의 쓰임
 *   java Constructors.java
 */
public class Constructors {
    static class Pizza {
        final String size;
        final int cheese;
        final boolean spicy;

        Pizza(String size, int cheese, boolean spicy) {   // 모든 일을 하는 "주" 생성자
            if (cheese < 0) throw new IllegalArgumentException("치즈는 0 이상: " + cheese);
            this.size = size;
            this.cheese = cheese;
            this.spicy = spicy;
            System.out.println("  [주 생성자] " + size + ", 치즈 " + cheese + ", 매운맛 " + spicy);
        }
        Pizza(String size, int cheese) { this(size, cheese, false); }   // 기본값을 채워 넘김
        Pizza(String size)             { this(size, 1); }               // 연쇄: → 2개짜리 → 3개짜리
    }

    static class Builder {                     // this를 돌려주는 메서드 → 연결 호출
        private final StringBuilder sb = new StringBuilder();
        Builder add(String s) { sb.append(s).append(' '); return this; }
        String build() { return sb.toString().trim(); }
    }

    static class Odd {
        void Odd() { System.out.println("나는 생성자가 아니라 메서드!"); }   // 반환 타입이 있으면 메서드
    }

    public static void main(String[] args) {
        System.out.println("new Pizza(\"L\")");
        new Pizza("L");
        System.out.println("new Pizza(\"M\", 3)");
        new Pizza("M", 3);
        try {
            new Pizza("S", -1);
        } catch (IllegalArgumentException e) {
            System.out.println("검증 실패 → " + e.getMessage());
        }
        System.out.println(new Builder().add("자바").add("생성자").add("this").build());
        Odd o = new Odd();          // 컴파일러가 만든 기본 생성자
        o.Odd();                    // 메서드로 불러야 실행됨
    }
}
