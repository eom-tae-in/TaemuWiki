/**
 * 04-04 실습 — 유연한 생성자 본문 (JDK 25 정식, JEP 513)
 *   java FlexibleBody.java            ← JDK 25
 *   (JDK 21로 컴파일하면 "call to this must be first statement in constructor" 오류)
 */
public class FlexibleBody {
    static class Range {
        final int lo, hi;
        Range(int lo, int hi) {
            if (lo > hi) throw new IllegalArgumentException(lo + " > " + hi);
            this.lo = lo;
            this.hi = hi;
        }
        Range(String text) {                                   // "3..7" 같은 문자열로 만들기
            String[] parts = text.split("\\.\\.");             // ← this(...) 앞에 문장! (25)
            if (parts.length != 2) throw new IllegalArgumentException("형식은 a..b: " + text);
            this(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]));
        }
    }

    static class Base {
        Base() { System.out.println("  Base 생성자가 describe() 호출 → " + describe()); }
        String describe() { return "base"; }
    }
    static class OldSub extends Base {                          // 예전 방식: super()가 먼저
        final int size;
        OldSub(int size) { super(); this.size = size; }
        @Override String describe() { return "size = " + size; }
    }
    static class NewSub extends Base {                          // 25: super() 전에 내 필드부터
        final int size;
        NewSub(int size) { this.size = size; super(); }
        @Override String describe() { return "size = " + size; }
    }

    public static void main(String[] args) {
        Range r = new Range("3..7");
        System.out.println("Range(\"3..7\") → lo = " + r.lo + ", hi = " + r.hi);
        try { new Range("3-7"); } catch (IllegalArgumentException e) { System.out.println("검증 → " + e.getMessage()); }
        System.out.println("new OldSub(42)");
        new OldSub(42);
        System.out.println("new NewSub(42)");
        new NewSub(42);
    }
}
