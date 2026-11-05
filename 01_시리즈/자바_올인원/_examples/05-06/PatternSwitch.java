import java.util.*;

/** switch 패턴 매칭: 타입 패턴, when 가드, case null, 완전성, enum 상수와의 혼합 */
public class PatternSwitch {

    sealed interface Shape permits Circle, Rect, Tri {}
    record Circle(double r) implements Shape {}
    record Rect(double w, double h) implements Shape {}
    record Tri(double base, double height) implements Shape {}

    // ① 기본: 타입 패턴 + when 가드, default 없음 (sealed라서 완전)
    static String describe(Shape s) {
        return switch (s) {
            case Circle c when c.r() == 0       -> "점";
            case Circle c                       -> "원 (넓이 %.1f)".formatted(Math.PI * c.r() * c.r());
            case Rect r when r.w() == r.h()     -> "정사각형 " + r.w();
            case Rect r                         -> "직사각형 " + r.w() + "x" + r.h();
            case Tri t                          -> "삼각형";
        };
    }

    // ② 아무 타입이나 switch: Object, 그리고 case null
    static String format(Object o) {
        return switch (o) {
            case null                    -> "(없음)";
            case Integer i when i < 0    -> "음수 " + i;
            case Integer i               -> "정수 " + i;
            case Long l                  -> "롱 " + l + "L";
            case String s when s.isBlank() -> "(빈 문자열)";
            case String s                -> "문자열 \"" + s + "\"";
            case int[] arr               -> "int 배열 길이 " + arr.length;
            case List<?> list            -> "리스트 " + list.size() + "개";
            default                      -> "기타 " + o.getClass().getSimpleName();
        };
    }

    // ③ case null이 없으면? → NPE
    static String noNull(Object o) {
        return switch (o) {
            case String s -> "문자열";
            default       -> "기타";      // default도 null은 안 받아요
        };
    }

    // ④ null과 default를 한 갈래로
    static String nullOrDefault(Object o) {
        return switch (o) {
            case String s       -> "문자열";
            case null, default  -> "문자열 아님(또는 null)";
        };
    }

    // ⑤ sealed 인터페이스를 구현한 enum: 상수를 한정 이름으로 바로 case에 (JDK 21+)
    sealed interface Currency permits Fiat, Crypto {}
    enum Fiat implements Currency { KRW, USD }
    record Crypto(String ticker) implements Currency {}

    static String symbol(Currency c) {
        return switch (c) {
            case Fiat.KRW          -> "₩";
            case Fiat.USD          -> "$";
            case Crypto(String t)  -> t;          // 레코드 패턴 (05-07)
        };
    }

    // ⑥ 패턴 switch "문"도 완전해야 해요
    static void log(Shape s) {
        switch (s) {
            case Circle c -> System.out.println("  log: 원");
            case Rect r   -> System.out.println("  log: 사각형");
            case Tri t    -> System.out.println("  log: 삼각형");
        }
    }

    public static void main(String[] args) {
        for (Shape s : List.of(new Circle(0), new Circle(1), new Rect(2, 2), new Rect(2, 3), new Tri(1, 1)))
            System.out.println("① " + describe(s));
        for (Object o : Arrays.asList(null, -5, 7, 9L, " ", "자바", new int[3], List.of(1, 2), 3.14))
            System.out.println("② " + format(o));
        try { noNull(null); } catch (NullPointerException e) { System.out.println("③ case null 없음 → NPE"); }
        System.out.println("④ " + nullOrDefault(null) + " / " + nullOrDefault(1));
        System.out.println("⑤ " + symbol(Fiat.KRW) + " " + symbol(Fiat.USD) + " " + symbol(new Crypto("BTC")));
        log(new Rect(1, 1));
    }
}
