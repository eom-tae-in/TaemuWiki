import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ReleaseProbe {
    record Sample(int count, int millis, int expected, int actual) {}

    public static void main(String[] args) {
        var rows = List.of(
            new Sample(15, 80, 201, 201),
            new Sample(3, 120, 409, 409),
            new Sample(1, 240, 201, 201),
            new Sample(1, 800, 201, 503)
        );
        var times = new ArrayList<Integer>();
        int mismatch = 0;
        int serverErrors = 0;
        for (var row : rows) {
            for (int i = 0; i < row.count(); i++) {
                times.add(row.millis());
                if (row.actual() != row.expected()) mismatch++;
                if (row.actual() >= 500 && row.actual() <= 599) serverErrors++;
            }
        }
        int n = times.size();
        if (n != 20) throw new AssertionError("incomplete sample");
        Collections.sort(times);
        int p95 = times.get((int) Math.ceil(0.95 * n) - 1);
        int p99 = times.get((int) Math.ceil(0.99 * n) - 1);
        double errorRate = 100.0 * serverErrors / n;
        System.out.println(String.format(Locale.ROOT,
            "n=%d p95=%d p99=%d mismatch=%d serverErrors=%.1f%%",
            n, p95, p99, mismatch, errorRate));
        if (p95 > 250 || errorRate > 1.0 || mismatch > 0) {
            throw new AssertionError("HOLD");
        }
        System.out.println("HTTP_CHECK_PASS");
    }
}
