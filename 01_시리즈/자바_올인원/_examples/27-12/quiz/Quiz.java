import java.util.List;
import java.util.stream.Gatherers;
import java.util.stream.Stream;

public class Quiz {
    record Pair(String k, int v) { }

    public static void main(String[] args) {
        System.out.println(Stream.of(1, 2, 3, 4, 5).gather(Gatherers.windowFixed(2)).toList() + " "
                + Stream.of(1, 2, 3, 4).gather(Gatherers.windowSliding(3)).toList());

        System.out.println(Stream.of(1, 2, 3, 4).gather(Gatherers.scan(() -> 0, Integer::sum)).toList() + " "
                + Stream.of(1, 2, 3, 4).gather(Gatherers.fold(() -> "", (acc, x) -> acc + x)).toList());

        int count = 0;
        for (var _ : List.of("a", "b", "c")) count++;
        Object o = new Pair("x", 7);
        String r = o instanceof Pair(var _, int v) ? "v=" + v : "none";
        System.out.println(count + " " + r);
    }
}
