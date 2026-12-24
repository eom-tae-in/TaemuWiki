import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 두 대여소를 함께 점검해요. 교착이 나면 처음부터 다시, 또는 처음부터 같은 순서로. 30번씩 되풀이해요. */
public class InspectTwo {
    static final int ROUNDS = 30;
    static final AtomicInteger deadlocks = new AtomicInteger();

    // #region inspect
    static void inspect(String db, List<String> order, CyclicBarrier afterFirst) throws Exception {
        for (int attempt = 1; ; attempt++) {
            try (var c = Sessions.open(db)) {
                c.setAutoCommit(false);
                try {
                    for (String station : order) {
                        LastStation.change(c, "UPDATE station_service SET revision=revision+1"
                                + " WHERE tenant_id='A' AND station_id=?", station);
                        if (attempt == 1 && afterFirst != null && station.equals(order.get(0)))
                            afterFirst.await(3, TimeUnit.SECONDS);      // 기록
                    }
                    c.commit();
                    return;
                } catch (SQLException e) {
                    c.rollback();                                       // 쥔 것을 모두 놓고
                    if (!LastStation.AGAIN.contains(e.getSQLState()) || attempt == 5) throw e;
                    deadlocks.incrementAndGet();
                }
            }
            Thread.sleep(ThreadLocalRandom.current().nextInt(5, 40));   // 무작위로 쉬었다가
        }
    }
    // #endregion

    public static void main(String[] args) throws Exception {
        var dir = java.nio.file.Path.of(args[0]);
        try (var pool = Executors.newFixedThreadPool(2)) {
            for (String db : Sessions.DBS.keySet()) for (boolean same : new boolean[]{false, true}) {
                deadlocks.set(0); int good = 0;
                for (int i = 0; i < ROUNDS; i++) {
                    if (i == 0) Sessions.setup(db, "stations.sql", dir); else Sessions.setup(db, "UPDATE station_service SET revision=0", dir);
                    var barrier = same ? null : new CyclicBarrier(2);
                    var a = pool.submit(() -> { inspect(db, List.of("S1", "S2"), barrier); return 0; });
                    var b = pool.submit(() -> { inspect(db, same ? List.of("S1", "S2") : List.of("S2", "S1"), barrier); return 0; });
                    a.get(20, TimeUnit.SECONDS); b.get(20, TimeUnit.SECONDS);
                    try (var c = Sessions.open(db)) { if (LastStation.one(c, "SELECT COUNT(*) FROM station_service WHERE is_open=1 AND revision=2") == 2) good++; }
                }
                System.out.printf("[%s] %s: 두 곳 모두 2번 점검됨 %d번, 교착 %d번%n", Sessions.DBS.get(db)[0], same ? "같은 순서      " : "엇갈린 순서+재시도", good, deadlocks.get());
                if (good != ROUNDS || (same && deadlocks.get() > 0)) throw new AssertionError();
            }
        }
    }
}
