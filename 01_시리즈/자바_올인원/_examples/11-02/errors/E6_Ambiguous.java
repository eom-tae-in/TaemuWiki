import java.util.function.*;
public class E6_Ambiguous {
    static void call(Consumer<String> c) { System.out.println("Consumer"); }
    static void call(Function<String, Integer> f) { System.out.println("Function"); }
    public static void main(String[] a) { call(s -> s.length()); }
}
