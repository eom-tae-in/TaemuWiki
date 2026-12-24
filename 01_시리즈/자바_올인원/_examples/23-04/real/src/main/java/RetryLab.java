import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

/** 23-04 ⑧~⑩ 재시도 — 본문의 inTransaction을 진짜 PostgreSQL 드라이버로: mvn -q compile exec:exec */
public class RetryLab {
    interface SqlWork<T> { T run(Connection c) throws SQLException; }

    static final AtomicInteger S40001 = new AtomicInteger(), S40P01 = new AtomicInteger();

    static <T> T inTransaction(int isolation, int maxAttempts, SqlWork<T> work) throws SQLException {
        for (int attempt = 1; ; attempt++) {
            try (Connection c = PgDocker.connect()) {
                c.setTransactionIsolation(isolation);
                c.setAutoCommit(false);
                try {
                    T result = work.run(c);          // 읽기부터 쓰기까지 "전부" 이 안에서 다시 실행
                    c.commit();
                    return result;
                } catch (SQLException e) {
                    c.rollback();
                    String state = e.getSQLState();
                    if ("40001".equals(state)) S40001.incrementAndGet();
                    if ("40P01".equals(state)) S40P01.incrementAndGet();
                    boolean retryable = "40001".equals(state) || "40P01".equals(state);
                    if (!retryable || attempt == maxAttempts) throw e;
                }
            }
            pause(ThreadLocalRandom.current().nextLong(10, 50L << Math.min(attempt, 4)));
        }
    }

    public static void main(String[] args) throws Exception {
        try (PgDocker pg = PgDocker.start()) {
            sql("CREATE TABLE stock (id int PRIMARY KEY, qty int NOT NULL)", "CREATE TABLE sent (id serial, who text)");
            stock();
            deadlock();
            sideEffect();
        }
    }

    // ⑧ ------------------------------------------------------------------
    static void stock() throws Exception {
        System.out.println("⑧ 재고 100개를 스레드 8개가 하나씩 10번 빼기 (읽고 → 자바에서 계산 → 쓰기). 기대: 20");
        run("READ COMMITTED,  재시도 없음 ", Connection.TRANSACTION_READ_COMMITTED, 1);
        run("REPEATABLE READ, 재시도 없음 ", Connection.TRANSACTION_REPEATABLE_READ, 1);
        run("REPEATABLE READ, 최대 3번    ", Connection.TRANSACTION_REPEATABLE_READ, 3);
        run("REPEATABLE READ, 최대 20번   ", Connection.TRANSACTION_REPEATABLE_READ, 20);
        run("SERIALIZABLE,    최대 20번   ", Connection.TRANSACTION_SERIALIZABLE, 20);
    }

    static void run(String name, int iso, int max) throws Exception {
        sql("TRUNCATE stock", "INSERT INTO stock VALUES (1, 100)");
        S40001.set(0);
        AtomicInteger ok = new AtomicInteger(), fail = new AtomicInteger();
        long t = System.nanoTime();
        CountDownLatch go = new CountDownLatch(1);
        try (var ex = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) ex.submit(() -> {
                go.await();
                for (int k = 0; k < 10; k++) {
                    try {
                        inTransaction(iso, max, c -> {
                            int qty = readQty(c, 1);
                            pause(2);                                     // 자바에서 계산하는 시간
                            return update(c, "UPDATE stock SET qty = ? WHERE id = ?", qty - 1, 1);
                        });
                        ok.incrementAndGet();
                    } catch (SQLException e) { fail.incrementAndGet(); }
                }
                return null;
            });
            go.countDown();
        }
        int left;
        try (Connection c = PgDocker.connect()) { left = readQty(c, 1); }
        System.out.printf("  %s → 성공 %d, 포기 %d, 40001 %d번 | 남은 재고 %d (성공한 만큼 줄었나? %b) %d ms%n", name, ok.get(), fail.get(), S40001.get(), left, 100 - left == ok.get(), (System.nanoTime() - t) / 1_000_000);
    }

    // ⑨ ------------------------------------------------------------------
    static void deadlock() throws Exception {
        System.out.println("\n⑨ 교착 상태 — 한쪽은 1번 → 2번, 다른 쪽은 2번 → 1번 순서로 잠금");
        for (int max : new int[] {1, 5}) {
            sql("TRUNCATE stock", "INSERT INTO stock VALUES (1, 100), (2, 100)");
            S40P01.set(0);
            CyclicBarrier both = new CyclicBarrier(2);
            List<String> res = new ArrayList<>();
            List<Thread> ts = new ArrayList<>();
            for (int[] order : new int[][] {{1, 2}, {2, 1}}) {
                AtomicInteger tries = new AtomicInteger();
                ts.add(Thread.ofVirtual().start(() -> {
                    String r;
                    long t = System.nanoTime();
                    try {
                        inTransaction(Connection.TRANSACTION_READ_COMMITTED, max, c -> {
                            update(c, "UPDATE stock SET qty = qty - ? WHERE id = ?", 1, order[0]);
                            if (tries.incrementAndGet() == 1) try { both.await(); } catch (Exception e) { }
                            return update(c, "UPDATE stock SET qty = qty - ? WHERE id = ?", 1, order[1]);
                        });
                        r = "성공(시도 " + tries + "번)";
                    } catch (SQLException e) { r = "실패 " + e.getSQLState(); }
                    synchronized (res) { res.add(r + " " + (System.nanoTime() - t) / 1_000_000 + "ms"); }
                }));
            }
            for (Thread t : ts) t.join();
            res.sort(null);
            try (Connection c = PgDocker.connect()) { System.out.println("  최대 " + max + "번 → " + res + ", 40P01 " + S40P01 + "번 | 남은 재고 " + readQty(c, 1) + ", " + readQty(c, 2)); }
        }
    }

    // ⑩ ------------------------------------------------------------------
    static void sideEffect() throws Exception {
        System.out.println("\n⑩ 재시도 단위 안의 '바깥 동작' — 첫 시도를 일부러 40001로 실패시킴");
        AtomicInteger mailInside = new AtomicInteger(), mailAfter = new AtomicInteger(), n = new AtomicInteger();
        inTransaction(Connection.TRANSACTION_READ_COMMITTED, 3, c -> {
            mailInside.incrementAndGet();                             // 트랜잭션 안에서 메일 발송 (되돌릴 수 없음)
            update(c, "UPDATE stock SET qty = qty - ? WHERE id = ?", 1, 1);
            try (Statement st = c.createStatement()) {
                st.executeUpdate("INSERT INTO sent (who) VALUES ('kim')");      // 아웃박스: 보낼 일을 같은 트랜잭션에 기록
                if (n.incrementAndGet() == 1) st.execute("DO $$ BEGIN RAISE EXCEPTION 'lab' USING ERRCODE = '40001'; END $$");
            }
            return null;
        });
        mailAfter.incrementAndGet();                                  // 커밋이 끝난 뒤 발송
        try (Connection c = PgDocker.connect(); Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM sent")) {
            rs.next();
            System.out.println("  안에서 보낸 메일 " + mailInside + "통 | 커밋 뒤에 보낸 메일 " + mailAfter + "통 | 아웃박스 표에 남은 '보낼 일' " + rs.getInt(1) + "건");
        }
    }

    static int readQty(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT qty FROM stock WHERE id = ?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    static int update(Connection c, String sql, int a, int b) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) { ps.setInt(1, a); ps.setInt(2, b); return ps.executeUpdate(); }
    }

    static void sql(String... all) throws SQLException {
        try (Connection c = PgDocker.connect(); Statement st = c.createStatement()) { for (String s : all) st.execute(s); }
    }

    static void pause(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
}
