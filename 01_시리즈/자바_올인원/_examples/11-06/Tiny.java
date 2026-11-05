import java.util.function.Function;

/** 11-06 ⑧ — javap로 볼 가장 작은 람다 */
public class Tiny {
    public static void main(String[] args) {
        int base = 10;
        Function<Integer, Integer> add = x -> x + base;
        System.out.println(add.apply(5));
    }
}
