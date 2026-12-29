package ch38;

import static lab.Lab.*;

import com.zaxxer.hikari.HikariDataSource;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** DB 연결은 모두 10개예요. A의 통계(300ms)가 100건씩 몰리는 동안 B의 대여(5ms)가 초당 50번 와요. 저마다 6초. */
public class Bulkhead {
    // #region gate
    static final Semaphore forA = new Semaphore(6);        // A의 통계가 쓸 수 있는 연결

    static boolean statsWithGate(HikariDataSource db) throws Exception {
        if (!forA.tryAcquire()) return false;              // 자리가 없으면 줄 세우지 않고 거절
        try { return query(db, 0.300); } finally { forA.release(); }
    }
    // #endregion
    static boolean query(HikariDataSource db, double seconds) throws Exception { try (var c = db.getConnection()) { one(c, "SELECT pg_sleep(?)", seconds); return true; } }

    interface Call { boolean go() throws Exception; }
    static void run(String name, Call a, Call b, boolean aBusy) throws Exception {
        var took = Collections.synchronizedList(new ArrayList<Double>()); var doneA = new AtomicInteger(); var refused = new AtomicInteger(); var go = new AtomicBoolean(true);
        try (var many = Executors.newVirtualThreadPerTaskExecutor()) {
            if (aBusy) for (int i = 0; i < 100; i++) many.submit(() -> { while (go.get()) { try { if (a.go()) { if (go.get()) doneA.incrementAndGet(); } else { refused.incrementAndGet(); Thread.sleep(200); } } catch (Exception e) { refused.incrementAndGet(); } } });
            Thread.sleep(1000); long t0 = System.nanoTime();
            for (int i = 0; i < 250; i++) { long due = t0 + i * 20_000_000L; Thread.sleep(Math.max(0, (due - System.nanoTime()) / 1_000_000)); many.submit(() -> { b.go(); took.add((System.nanoTime() - due) / 1e6); return null; }); }
            go.set(false);
        }
        say("%sB의 대여 p50 %,5.0fms p99 %,5.0fms   A 끝남 %3d건 거절 %,5d번", pad(name, 22), percentile(took, 50), percentile(took, 99), doneA.get(), refused.get());
    }
    public static void main(String[] x) throws Exception {
        try (var all = pool(10)) {
            run("A가 없을 때", null, () -> query(all, 0.005), false);
            run("함께 씀", () -> query(all, 0.300), () -> query(all, 0.005), true);
            run("A는 여섯까지", () -> statsWithGate(all), () -> query(all, 0.005), true);
        }
        try (var poolA = pool(5); var poolB = pool(5)) { run("풀을 다섯씩 나눔", () -> query(poolA, 0.300), () -> query(poolB, 0.005), true); }
        System.exit(0);
    }
}
