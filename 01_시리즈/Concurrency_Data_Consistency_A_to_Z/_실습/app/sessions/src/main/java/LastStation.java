import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** 두 관리자가 동시에 서로 다른 대여소를 닫아요. 한 곳은 늘 열려 있어야 해요. 고친 방법마다 되풀이해서 확인해요. */
public class LastStation {
    static final int ROUNDS = 100;
    interface Close { boolean run(Connection c, String tenant, String station, Runnable afterRead) throws SQLException; }
    static final Set<String> AGAIN = Set.of("40001", "40P01");      // 직렬화 실패, 교착: 처음부터 다시 해도 되는 오류

    static int one(Connection c, String sql, Object... args) throws SQLException {
        try (var p = c.prepareStatement(sql)) { set(p, args); try (var r = p.executeQuery()) { r.next(); return r.getInt(1); } }
    }
    static int change(Connection c, String sql, Object... args) throws SQLException {
        try (var p = c.prepareStatement(sql)) { set(p, args); return p.executeUpdate(); }
    }
    static void set(PreparedStatement p, Object... args) throws SQLException { for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]); }

    // #region plain
    static boolean closeIfNotLast(Connection c, String tenant, String station, Runnable afterRead) throws SQLException {
        int open = one(c, "SELECT COUNT(*) FROM station_service WHERE tenant_id=? AND is_open=1", tenant);
        afterRead.run();                                            // 기록
        if (open < 2) return false;                                 // 마지막 한 곳이면 닫지 않아요
        return change(c, "UPDATE station_service SET is_open=0, revision=revision+1"
                + " WHERE tenant_id=? AND station_id=? AND is_open=1", tenant, station) == 1;
    }
    // #endregion
    // #region gate
    static boolean closeThroughGate(Connection c, String tenant, String station,
                                    Runnable afterRead) throws SQLException {
        // 번호를 먼저, 수는 그다음에 읽어요
        int seen = one(c, "SELECT gate_version FROM service_area"
                + " WHERE tenant_id=?", tenant);
        int open = one(c, "SELECT COUNT(*) FROM station_service"
                + " WHERE tenant_id=? AND is_open=1", tenant);
        afterRead.run();                                            // 기록
        if (open < 2) return false;
        if (change(c, "UPDATE service_area SET gate_version=gate_version+1"
                + " WHERE tenant_id=? AND gate_version=?", tenant, seen) == 0)
            throw new SQLException("그새 바뀌었어요", "40001");  // 처음부터 다시
        return change(c, "UPDATE station_service"
                + " SET is_open=0, revision=revision+1"
                + " WHERE tenant_id=? AND station_id=? AND is_open=1",
                tenant, station) == 1;
    }
    // #endregion

    static final AtomicInteger retries = new AtomicInteger();
    // #region retry
    static boolean inTransaction(String db, int level, Close close,
            String tenant, String station, Runnable afterRead) throws Exception {
        for (int attempt = 1; ; attempt++) {
            try (var c = Sessions.open(db)) {
                c.setTransactionIsolation(level);
                c.setAutoCommit(false);
                try {
                    boolean closed = close.run(c, tenant, station,
                            attempt == 1 ? afterRead : () -> { });
                    c.commit();                 // 여기서도 거절될 수 있어요
                    return closed;
                } catch (SQLException e) {
                    c.rollback();
                    if (!AGAIN.contains(e.getSQLState()) || attempt == 5) throw e;
                    retries.incrementAndGet();
                }
            }
            Thread.sleep(ThreadLocalRandom.current().nextInt(5, 30));
        }
    }
    // #endregion

    static void check(String db, String name, int level, Close close) throws Exception {
        int none = 0, both = 0, oneOnly = 0; retries.set(0);
        try (var pool = Executors.newFixedThreadPool(2); var c = Sessions.open(db)) {
            for (int i = 0; i < ROUNDS; i++) {
                change(c, "UPDATE station_service SET is_open=1, revision=0"); change(c, "UPDATE service_area SET gate_version=0");
                var read = new CyclicBarrier(2);
                Runnable meet = () -> { try { read.await(3, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); } };
                var a = pool.submit(() -> inTransaction(db, level, close, "A", "S1", meet));
                var b = pool.submit(() -> inTransaction(db, level, close, "A", "S2", meet));
                int closed = (a.get(10, TimeUnit.SECONDS) ? 1 : 0) + (b.get(10, TimeUnit.SECONDS) ? 1 : 0);
                int open = one(c, "SELECT COUNT(*) FROM station_service WHERE tenant_id='A' AND is_open=1");
                if (open == 0) none++;
                if (closed == 2) both++;
                if (closed == 1 && open == 1) oneOnly++;
            }
        }
        System.out.printf("  %-28s 한 곳만 닫힘 %d번, 둘 다 닫힘 %d번, 다시 시도 %d번%n", name, oneOnly, none, retries.get());
        if (!name.startsWith("그냥") && oneOnly != ROUNDS) throw new AssertionError(name);
    }

    public static void main(String[] args) throws Exception {
        var dir = java.nio.file.Path.of(args[0]);
        for (String db : Sessions.DBS.keySet()) {
            System.out.println("[" + Sessions.DBS.get(db)[0] + "] 두 명이 동시에 닫기, " + ROUNDS + "번");
            Sessions.setup(db, "stations.sql", dir);
            check(db, "그냥 세고 닫기, RR", Connection.TRANSACTION_REPEATABLE_READ, LastStation::closeIfNotLast);
            check(db, "공통 행, RC", Connection.TRANSACTION_READ_COMMITTED, LastStation::closeThroughGate);
            check(db, "공통 행, RR", Connection.TRANSACTION_REPEATABLE_READ, LastStation::closeThroughGate);
            check(db, "SERIALIZABLE + 다시 시도", Connection.TRANSACTION_SERIALIZABLE, LastStation::closeIfNotLast);
            // 다른 지역끼리는 서로 기다리지 않아요
            Sessions.setup(db, "INSERT INTO service_area VALUES ('B', 0);\nINSERT INTO station_service VALUES ('B','S1',1,0), ('B','S2',1,0)", dir);
            try (var a = Sessions.open(db)) {
                a.setAutoCommit(false);
                change(a, "UPDATE service_area SET gate_version=gate_version+1 WHERE tenant_id='A'");     // A 지역이 문을 쥔 채
                long t = System.nanoTime();
                boolean closed = inTransaction(db, Connection.TRANSACTION_READ_COMMITTED, LastStation::closeThroughGate, "B", "S1", () -> { });
                System.out.printf("  A 지역의 문이 잠긴 동안 B 지역 닫기: %s, %s%n", closed ? "성공" : "실패", (System.nanoTime() - t) / 1_000_000 < 500 ? "기다리지 않음" : "기다림");
                a.rollback();
            }
        }
    }
}
