import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class OneBike {
    enum Mode { CHECK_THEN_SET, SHARED_CAS, SEPARATE_CAS }

    // #region take
    static boolean take(AtomicBoolean free, CyclicBarrier gate, Mode mode)
            throws Exception {
        boolean observed = free.get();
        gate.await(5, TimeUnit.SECONDS);  // 두 참가자가 읽기를 마친 뒤 진행
        if (!observed) return false;
        if (mode == Mode.CHECK_THEN_SET) {
            free.set(false);
            return true;
        }
        return free.compareAndSet(true, false);
    }
    // #endregion

    static int run(ExecutorService pool, Mode mode) throws Exception {
        var left = new AtomicBoolean(true);
        var right = mode == Mode.SEPARATE_CAS ? new AtomicBoolean(true) : left;
        var gate = new CyclicBarrier(2);
        Future<Boolean> u1 = pool.submit(() -> take(left, gate, mode));
        Future<Boolean> u2 = pool.submit(() -> take(right, gate, mode));
        boolean a = u1.get(8, TimeUnit.SECONDS);
        boolean b = u2.get(8, TimeUnit.SECONDS);
        if (left.get() || right.get()) throw new AssertionError("still free");
        return (a ? 1 : 0) + (b ? 1 : 0);
    }

    public static void main(String[] args) throws Exception {
        int rounds = args.length == 0 ? 1 : Integer.parseInt(args[0]);
        if (rounds < 1) throw new IllegalArgumentException("rounds");
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (Mode mode : Mode.values()) {
                int expected = mode == Mode.SHARED_CAS ? 1 : 2;
                int winners = 0;
                for (int i = 0; i < rounds; ++i) {
                    winners = run(pool, mode);
                    if (winners != expected) throw new AssertionError(mode);
                }
                System.out.printf("%s winners=%d rounds=%d%n",
                                  mode, winners, rounds);
            }
        }
    }
}
