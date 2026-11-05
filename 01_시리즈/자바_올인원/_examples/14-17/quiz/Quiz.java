import java.util.concurrent.StructuredTaskScope;
import java.util.concurrent.StructuredTaskScope.*;

public class Quiz {
    public static void main(String[] args) throws Exception {
        String r1;
        try (var scope = StructuredTaskScope.open(Joiner.<Integer>awaitAll())) {
            Subtask<Integer> a = scope.fork(() -> 1);
            Subtask<Integer> b = scope.fork(() -> { throw new IllegalStateException("x"); });
            scope.join();
            r1 = a.state() + " " + a.get() + " " + b.state() + " " + b.exception().getClass().getSimpleName();
        }

        String r2;
        try (var scope = StructuredTaskScope.open(Joiner.<String>anySuccessfulResultOrThrow())) {
            scope.fork(() -> { Thread.sleep(500); return "slow"; });
            scope.fork(() -> "fast");
            r2 = scope.join();
        }

        String r3;
        try (var scope = StructuredTaskScope.open()) {
            scope.fork(() -> 1);
            scope.fork(() -> { throw new ArithmeticException(); });
            scope.join();
            r3 = "joined";
        } catch (FailedException e) {
            r3 = e.getCause().getClass().getSimpleName();
        }
        System.out.println(r1 + " " + r2 + " " + r3);
    }
}
