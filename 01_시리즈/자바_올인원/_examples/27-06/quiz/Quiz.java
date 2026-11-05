import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** 27-06 퀴즈 2: 출력 예측 — List.copyOf, 불변 컬렉션의 규칙, 9·10의 작은 API들. */
public class Quiz {
    public static void main(String[] args) {
        var list = new ArrayList<>(List.of(3, 1, 2));
        List<Integer> view = List.copyOf(list);
        list.add(0);
        System.out.println(view + " " + list.size() + " " + (List.copyOf(view) == view));

        String r, s;
        try { List.of(1, null); r = "ok"; } catch (NullPointerException e) { r = "NPE"; }
        try { Set.of("a", "a"); s = "ok"; } catch (IllegalArgumentException e) { s = "IAE"; }
        System.out.println(r + " " + s + " " + Stream.of(1, 2, 3, 10, 4).takeWhile(x -> x < 5).toList());

        System.out.println(Optional.of(5).stream().count() + " " + Stream.iterate(1, x -> x <= 100, x -> x * 3).toList() + " "
                + Objects.requireNonNullElse(null, "d"));
    }
}
