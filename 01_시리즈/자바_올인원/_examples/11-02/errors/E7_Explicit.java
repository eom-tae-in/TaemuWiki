import java.util.function.*;
public class E7_Explicit {
    static void call(Consumer<String> c) { System.out.println("Consumer"); }
    static void call(Function<String, Integer> f) { System.out.println("Function"); }
    public static void main(String[] a) { call((String s) -> s.length()); }
}
