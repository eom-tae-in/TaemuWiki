/** 레코드 패턴과 null: 바깥 레코드가 null이면 안 맞고, 안쪽 컴포넌트는 "무조건 패턴"이면 null도 맞아요 */
public class NullAndRemainder {
    record Box(Object value) {}
    record Named(String name) {}

    static String a(Object o) {
        return switch (o) {
            case Box(String s)  -> "Box(String) " + s;
            case Box(Object v)  -> "Box(Object) " + v;     // Object는 컴포넌트 타입과 같아서 무조건 → null도 맞음
            case null           -> "null 자체";
            default             -> "기타";
        };
    }

    static String b(Named n) {
        return switch (n) {
            case Named(String s) -> "이름=" + s;           // String = 컴포넌트 타입 → null 컴포넌트도 맞음
        };
    }

    // 접근자가 예외를 던지면? → MatchException으로 감싸져요
    record Weird(int v) {
        public int v() { throw new IllegalStateException("접근자 폭발"); }
    }
    static String c(Object o) {
        return switch (o) {
            case Weird(int v) -> "v=" + v;
            default -> "기타";
        };
    }

    public static void main(String[] args) {
        System.out.println(a(new Box("hi")) + " | " + a(new Box(42)) + " | " + a(new Box(null)) + " | " + a(null));
        System.out.println(b(new Named("태인")) + " | " + b(new Named(null)));
        try { c(new Weird(1)); }
        catch (MatchException e) { System.out.println("MatchException ← 원인: " + e.getCause()); }
    }
}
