import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

public class Quiz {
    static class Report {
        String header() { return "R@" + LocalDate.now(clock()).getDayOfWeek(); }
        Clock clock() { return Clock.systemUTC(); }          // 하위 클래스가 바꿀 수 있는 자리(이음매)
    }

    static int legacyRound(double v) { return (int) (v + 0.5); }

    public static void main(String[] args) {
        Clock fri = Clock.fixed(Instant.parse("2026-10-30T00:00:00Z"), ZoneOffset.UTC);
        Report test = new Report() { @Override Clock clock() { return fri; } };
        System.out.println(test.header() + " " + LocalDate.now(fri.withZone(ZoneId.of("America/Los_Angeles"))).getDayOfWeek());

        List<Double> changed = new ArrayList<>();
        for (double v : new double[]{-1.7, -0.7, -0.5, 0.5, 1.5, 2.5})
            if (legacyRound(v) != Math.round(v)) changed.add(v);
        System.out.println(changed);

        IntPredicate orig = x -> x >= 100, mutant = x -> x > 100;
        int[] coarse = {50, 99, 101, 150}, edge = {99, 100, 101};
        int k1 = 0, k2 = 0;
        for (int x : coarse) if (orig.test(x) != mutant.test(x)) k1++;
        for (int x : edge) if (orig.test(x) != mutant.test(x)) k2++;
        System.out.println(k1 + " " + k2);
    }
}
