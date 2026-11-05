import java.util.function.*;

/** 11-07 ⑩ — 합성한 함수 안에서 예외가 나면 스택 트레이스는? */
public class TraceDemo {
    public static void main(String[] a) {
        Function<String, Integer> parse = Integer::parseInt;
        Function<String, String> trim = String::trim;
        Function<Integer, Integer> inv = x -> 100 / x;
        try { trim.andThen(parse).andThen(inv).apply(" 0 "); }
        catch (ArithmeticException e) { for (var el : e.getStackTrace()) System.out.println("⑩ " + el); }
    }
}
