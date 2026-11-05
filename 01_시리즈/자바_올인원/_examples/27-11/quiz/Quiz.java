import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;

public class Quiz {
    sealed interface Expr permits Num, Add, Mul { }
    record Num(int v) implements Expr { }
    record Add(Expr l, Expr r) implements Expr { }
    record Mul(Expr l, Expr r) implements Expr { }

    static int eval(Expr e) {
        return switch (e) {
            case Num n -> n.v();
            case Add(Num(var a), Num(var b)) when a == 0 -> b;
            case Add(var l, var r) -> eval(l) + eval(r);
            case Mul(var l, var r) -> eval(l) * eval(r);
        };
    }

    static String kind(Object o) {
        return switch (o) {
            case null -> "null";
            case Integer i when i > 10 -> "big";
            case Integer i -> "int";
            case String s -> "str" + s.length();
            default -> "other";
        };
    }

    public static void main(String[] args) {
        Expr e = new Add(new Num(0), new Mul(new Num(3), new Num(4)));
        System.out.println(eval(e) + " " + eval(new Add(new Num(0), new Num(5))) + " "
                + kind(null) + " " + kind(42) + " " + kind(7) + " " + kind("hey"));

        List<Integer> list = new ArrayList<>(List.of(1, 2, 3));
        List<Integer> rev = list.reversed();
        rev.add(0);
        var set = new LinkedHashSet<>(List.of("a", "b", "c"));
        set.addFirst("c");
        System.out.println(list + " " + rev.getFirst() + " " + set + " " + set.reversed());

        var map = new LinkedHashMap<String, Integer>();
        map.put("x", 1);
        map.put("y", 2);
        map.putFirst("y", 3);
        System.out.println(map + " " + Math.clamp(15, 0, 10) + " " + new StringBuilder().repeat("ab", 2) + " " + map.pollLastEntry());
    }
}
