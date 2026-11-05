import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Quiz {
    record P(int x, int y) {
        P {
            if (x > y) { int t = x; x = y; y = t; }
        }
    }

    public static void main(String[] args) {
        String day = "SAT";
        int n = switch (day) {
            case "SAT", "SUN" -> 0;
            default -> { int len = day.length(); yield len * 2; }
        };
        String tb = """
            ab
              c\
            d
            """;
        System.out.println(n + " " + tb.length() + " " + tb.lines().count());

        P p = new P(5, 2);
        Object o = p;
        String r = (o instanceof P q && q.x() < q.y()) ? q.toString() : "no";
        System.out.println(r + " " + p.equals(new P(2, 5)) + " " + (p.hashCode() == new P(2, 5).hashCode()));

        String stats = Stream.of(3, 1, 4, 1, 5)
                .collect(Collectors.teeing(Collectors.counting(), Collectors.summingInt(x -> x), (c, s) -> s + "/" + c));
        List<Integer> l = Stream.of(1, 2).toList();
        String m;
        try { l.add(3); m = "added"; } catch (UnsupportedOperationException e) { m = "UOE"; }
        System.out.println(stats + " " + m + " " + "x".indent(2).length());
    }
}
