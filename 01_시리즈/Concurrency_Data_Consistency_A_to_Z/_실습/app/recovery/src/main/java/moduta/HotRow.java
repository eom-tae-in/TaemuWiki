package moduta;

import static moduta.Db.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.stream.*;

/** 한 행을 5ms씩 잠그는 일 400건. 연결을 늘리면 빨라질까요? 모두 같은 자전거일 때와 저마다 다를 때를 견줘요. */
class HotRow {
    static final int JOBS = 400;
    public static void main(String[] args) throws Exception {
        Db.each(db -> {
            db.run("schema.sql"); db.jdbc.sql("INSERT INTO bike VALUES " + IntStream.range(0, JOBS).mapToObj(i -> "('A', 'N" + i + "', 'AVAILABLE', 7)").collect(Collectors.joining(", "))).update();
            for (boolean same : new boolean[]{true, false}) for (int workers : new int[]{5, 20}) say("%s, 연결 %d개: 1초에 %d건", same ? "모두 B17 한 대" : "저마다 다른 자전거", workers, perSecond(db, same, workers));
        });
    }
    static long perSecond(Db db, boolean same, int workers) throws Exception {
        String nap = db.name.equals("mysql") ? "DO SLEEP(0.005)" : "SELECT pg_sleep(0.005)"; var next = new AtomicInteger(); var ready = new CyclicBarrier(workers + 1);
        try (var pool = Executors.newFixedThreadPool(workers)) {
            var all = new ArrayList<Future<?>>();
            for (int w = 0; w < workers; w++) all.add(pool.submit(() -> { try (var c = TwoPhase.open(db.name)) {
                c.setAutoCommit(false); ready.await();
                // #region hold
                for (int i; (i = next.getAndIncrement()) < JOBS; ) {
                    String bike = same ? "B17" : "N" + i;
                    TwoPhase.run(c, "UPDATE bike SET version_no = version_no + 1 "
                            + "WHERE tenant_id = 'A' AND bike_id = '" + bike + "'");
                    TwoPhase.run(c, nap);                // 잠근 채 5ms
                    c.commit();                          // 여기서 다음 차례
                }
                // #endregion
            } return null; }));
            ready.await(); long begin = System.nanoTime(); for (var f : all) f.get(); return Math.round(JOBS * 1e9 / (System.nanoTime() - begin));
        }
    }
}
