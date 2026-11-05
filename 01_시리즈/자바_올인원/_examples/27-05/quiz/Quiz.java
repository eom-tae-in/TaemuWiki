import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

/** 27-05 퀴즈 2: 출력 예측 — 람다 객체, default 메서드 충돌, 스트림 지연 평가, Optional·java.time. */
public class Quiz {
    interface A { default String hi() { return "A"; } }
    interface B extends A { default String hi() { return "B"; } }
    static class C implements A, B { }

    static Supplier<String> lam() { return () -> "x"; }
    static int made;
    static String make(String s) { made++; return s; }

    public static void main(String[] args) {
        System.out.println((lam() == lam()) + " " + new C().hi() + " " + lam().getClass().isHidden());

        List<String> log = new ArrayList<>();
        int r = Stream.of(1, 2, 3, 4)
                .map(x -> { log.add("m" + x); return x * 2; })
                .filter(x -> { log.add("f" + x); return x > 4; })
                .findFirst().orElse(-1);
        System.out.println(r + " " + log);

        String v = Optional.of("x").orElse(make("a")) + Optional.of("y").orElseGet(() -> make("b"));
        System.out.println(v + " " + made + " " + LocalDate.of(2024, 2, 29).plusYears(1) + " " + LocalDate.of(2024, 1, 31).plusMonths(1));
    }
}
