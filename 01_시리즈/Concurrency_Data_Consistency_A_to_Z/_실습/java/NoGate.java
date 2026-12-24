import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

/** 배리어 없이 그냥 동시에 시키면 얼마나 자주 틀릴까? 숫자는 실행할 때마다 달라요. */
public class NoGate {
    static boolean take(AtomicBoolean free) {
        if (!free.get()) return false;
        free.set(false);
        return true;
    }

    public static void main(String[] args) throws Exception {
        int rounds = 100_000;
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (int run = 1; run <= 5; run++) {
                int both = 0;
                for (int i = 0; i < rounds; i++) {
                    var free = new AtomicBoolean(true);
                    var a = pool.submit(() -> take(free));
                    var b = pool.submit(() -> take(free));
                    if (a.get() & b.get()) both++;
                }
                System.out.printf("%d번째 실행: %,d번 중 두 명 성공 %d번%n", run, rounds, both);
            }
        }
    }
}
