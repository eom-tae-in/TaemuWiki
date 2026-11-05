import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import pool.MiniPool;

/** PoolLab이 미니 PostgreSQL 드라이버와 MiniPool을 클래스 경로에 올려 띄우는 자식 프로그램. */
public class PoolChild {
    static final String URL = "jdbc:minipg://127.0.0.1:54329/postgres";
    static final long T0 = System.nanoTime();

    public static void main(String[] args) throws Exception {
        try (Connection c = open()) { exec(c, "CREATE TABLE orders(id SERIAL PRIMARY KEY, who TEXT)"); }
        cost();
        exhaustion();
        leak();
        dirtyState();
        deadAndLifetime();
        sizing();
        poolDeadlock();
    }

    // ── 도우미 ───────────────────────────────────────────────────────
    static Connection open() throws SQLException { Properties p = new Properties(); p.setProperty("user", "test"); return DriverManager.getConnection(URL, p); }
    static void exec(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement()) { st.execute(sql); } }
    static String one(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getString(1); } }
    static String pid(Connection c) throws SQLException { return one(c, "SELECT pg_backend_pid()"); }
    static MiniPool pool(String name, int max, java.util.function.Consumer<MiniPool.Config> tune) throws SQLException {
        MiniPool.Config cfg = new MiniPool.Config();
        cfg.name = name; cfg.factory = PoolChild::open; cfg.maxSize = max;
        tune.accept(cfg);
        return new MiniPool(cfg);
    }
    static long msSince(long t) { return (System.nanoTime() - t) / 1_000_000; }
    static long round(long ms, int unit) { return Math.round(ms / (double) unit) * unit; }
    static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); } }
    static String err(SQLException e) { return e.getClass().getSimpleName() + " " + e.getSQLState() + " (" + e.getMessage() + ")"; }

    // ① ------------------------------------------------------------------
    static void cost() throws Exception {
        System.out.println("① 연결 하나의 값 — 'SELECT 1' 한 번을 200번");
        for (int i = 0; i < 30; i++) try (Connection c = open()) { one(c, "SELECT 1"); }          // 데우기
        int n = 200;
        long t = System.nanoTime();
        for (int i = 0; i < n; i++) try (Connection c = open()) { one(c, "SELECT 1"); }
        double fresh = (System.nanoTime() - t) / 1e6 / n;
        try (MiniPool p = pool("cost", 5, c -> { })) {
            for (int i = 0; i < 30; i++) try (Connection c = p.getConnection()) { one(c, "SELECT 1"); }
            t = System.nanoTime();
            for (int i = 0; i < n; i++) try (Connection c = p.getConnection()) { one(c, "SELECT 1"); }
            double pooled = (System.nanoTime() - t) / 1e6 / n;
            System.out.printf("  매번 새 연결(연결 → 질의 → 닫기)  평균 %.2f ms%n", fresh);
            System.out.printf("  풀에서 빌리고 반납                평균 %.3f ms  → 약 %.0f배%n", pooled, fresh / pooled);
            List<String> a = new ArrayList<>(), b = new ArrayList<>();
            for (int i = 0; i < 3; i++) try (Connection c = open()) { a.add(pid(c)); }
            for (int i = 0; i < 3; i++) try (Connection c = p.getConnection()) { b.add(pid(c)); }
            System.out.println("  서버 프로세스 번호(pg_backend_pid) — 새 연결 3번: " + (new HashSet<>(a).size()) + "개 서로 다름 / 풀에서 3번: " + (new HashSet<>(b).size()) + "개(같은 프로세스 재사용)");
            System.out.println("  풀이 실제로 만든 연결: " + p.created.get() + "개 (빌린 횟수 " + (30 + n + 3) + "번)");
        }
        List<Connection> held = new ArrayList<>();
        try (Connection watch = open()) {
            String before = one(watch, "SELECT count(*) FROM pg_stat_activity WHERE backend_type = 'client backend'");
            for (int i = 0; i < 20; i++) held.add(open());
            String after = one(watch, "SELECT count(*) FROM pg_stat_activity WHERE backend_type = 'client backend'");
            System.out.println("  연결 20개를 더 열면 서버의 클라이언트 프로세스: " + before + " → " + after + "  ← 연결 하나 = 서버 프로세스 하나");
            System.out.println("  서버 설정 max_connections = " + one(watch, "SHOW max_connections"));
        } finally { for (Connection c : held) c.close(); }
    }

    // ② ------------------------------------------------------------------
    static void exhaustion() throws Exception {
        System.out.println("\n② 풀 고갈 — 최대 2개, 기다림 한도 300ms, 요청 셋이 각자 연결을 쥐고 800ms 동안 외부 API를 기다림");
        try (MiniPool p = pool("small", 2, c -> { c.connectionTimeoutMs = 300; c.prefill = 2; })) {
            List<String> log = Collections.synchronizedList(new ArrayList<>());
            long start = System.nanoTime();
            ExecutorService ex = Executors.newFixedThreadPool(3);
            List<Future<?>> fs = new ArrayList<>();
            for (int i = 1; i <= 3; i++) {
                int id = i;
                fs.add(ex.submit(() -> {
                    sleep((id - 1) * 50L);
                    long t = System.nanoTime();
                    try (Connection c = p.getConnection()) {
                        log.add(String.format("  t≈%4dms 요청%d 연결 얻음(%dms 기다림)", round(msSince(start), 50), id, msSince(t)));
                        one(c, "SELECT 1");
                        sleep(800);
                    } catch (SQLException e) {
                        log.add(String.format("  t≈%4dms 요청%d 실패: %s", round(msSince(start), 50), id, err(e)));
                    }
                    return null;
                }));
            }
            for (Future<?> f : fs) f.get();
            long t = System.nanoTime();
            try (Connection c = p.getConnection()) { log.add(String.format("  t≈%4dms 요청4 연결 얻음(%dms 기다림) ← 앞의 요청들이 반납한 뒤", round(msSince(start), 50), msSince(t))); }
            ex.shutdown();
            log.forEach(System.out::println);
        }
    }

    // ③ ------------------------------------------------------------------
    static void leak() throws Exception {
        System.out.println("\n③ 누수 — 최대 3개, 누수 감지 200ms. close()를 잊은 메서드를 세 번 부른 뒤 정상 요청");
        try (MiniPool p = pool("leaky", 3, c -> { c.connectionTimeoutMs = 300; c.leakDetectionMs = 200; })) {
            for (int i = 0; i < 3; i++) forgetToClose(p);
            sleep(300);
            p.events.forEach(e -> System.out.println("  [풀 경고] " + e));
            try (Connection c = p.getConnection()) { System.out.println("  정상 요청: 성공"); }
            catch (SQLException e) { System.out.println("  정상 요청: " + err(e)); }
        }
    }

    static void forgetToClose(MiniPool p) throws SQLException {
        Connection c = p.getConnection();                       // try-with-resources를 안 썼어요
        one(c, "SELECT 1");
    }                                                           // 반납 안 됨

    // ④ ------------------------------------------------------------------
    static void dirtyState() throws Exception {
        System.out.println("\n④ 상태 오염 — 연결 1개짜리 풀. 사용자1이 autoCommit=false로 주문을 넣고 커밋을 잊은 채 반납, 사용자2는 평범하게 주문");
        for (boolean reset : new boolean[] { false, true }) {
            try (Connection admin = open()) { exec(admin, "TRUNCATE orders"); }
            try (MiniPool p = pool(reset ? "reset" : "naive", 1, c -> c.resetOnReturn = reset)) {
                try (Connection c = p.getConnection()) { c.setAutoCommit(false); exec(c, "INSERT INTO orders(who) VALUES ('사용자1')"); }     // commit을 잊음
                String seen;
                boolean ac;
                try (Connection c = p.getConnection()) { ac = c.getAutoCommit(); exec(c, "INSERT INTO orders(who) VALUES ('사용자2')"); seen = one(c, "SELECT string_agg(who, ',' ORDER BY id) FROM orders"); }
                String committed;
                try (Connection other = open()) { committed = one(other, "SELECT coalesce(string_agg(who, ',' ORDER BY id), '없음') FROM orders"); }
                System.out.printf("  %s 사용자2가 받은 autoCommit=%s, 사용자2 연결에서 보이는 주문 [%s], 다른 연결에서 보이는(커밋된) 주문 [%s]%n",
                        reset ? "반납 때 되돌림:   " : "되돌리지 않는 풀:", ac, seen, committed);
                p.events.forEach(e -> System.out.println("      [풀] " + e));
            }
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void deadAndLifetime() throws Exception {
        System.out.println("\n⑤ 죽은 연결과 수명 — 쉬고 있는 풀 연결 2개를 서버에서 강제로 끊음(pg_terminate_backend)");
        for (boolean validate : new boolean[] { false, true }) {
            try (MiniPool p = pool(validate ? "check" : "nocheck", 2, c -> { c.prefill = 2; c.validate = validate; c.aliveBypassMs = 100; })) {
                String before;
                try (Connection c = p.getConnection()) { before = pid(c); }
                try (Connection admin = open()) { one(admin, "SELECT count(pg_terminate_backend(pid)) FROM pg_stat_activity WHERE backend_type = 'client backend' AND pid <> pg_backend_pid()"); }
                sleep(200);
                try (Connection c = p.getConnection()) {
                    System.out.printf("  %s 질의 성공, 서버 프로세스 %s → %s%n", validate ? "빌릴 때 검사(isValid):" : "검사 없음:            ", before, pid(c));
                } catch (SQLException e) {
                    System.out.printf("  %s %s%n", validate ? "빌릴 때 검사(isValid):" : "검사 없음:            ", err(e));
                }
                try (Connection c = p.getConnection()) { pid(c); System.out.println("      다음 요청: 성공"); }
                catch (SQLException e) { System.out.println("      다음 요청: " + err(e)); }
                p.events.forEach(e -> System.out.println("      [풀] " + e));
            }
        }
        try (MiniPool p = pool("life", 1, c -> c.maxLifetimeMs = 500)) {
            String a, b, c2;
            try (Connection c = p.getConnection()) { a = pid(c); }
            try (Connection c = p.getConnection()) { b = pid(c); }
            sleep(600);
            try (Connection c = p.getConnection()) { c2 = pid(c); }
            System.out.println("  수명 500ms: 서버 프로세스 " + a + " → " + b + "(재사용) → 600ms 뒤 " + c2 + "(새 연결)");
            p.events.forEach(e -> System.out.println("      [풀] " + e));
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void sizing() throws Exception {
        String io = "SELECT pg_sleep(0.02)", cpu = "SELECT sum(i) FROM generate_series(1, 400000) i";
        double cpuMs;
        try (Connection c = open()) { for (int i = 0; i < 5; i++) one(c, cpu); long t = System.nanoTime(); for (int i = 0; i < 10; i++) one(c, cpu); cpuMs = (System.nanoTime() - t) / 1e6 / 10; }
        System.out.printf("%n⑥ 풀 크기와 처리량 — 스레드 16개가 10번씩(160번) 질의. CPU 2개. 대기형 pg_sleep(20ms) / 계산형 합계(혼자 돌 때 %.0fms)%n", cpuMs);
        for (String[] w : new String[][] { { "대기형", io }, { "계산형", cpu } }) {
            for (int size : new int[] { 1, 2, 4, 8, 16 }) {
                try (MiniPool p = pool("size" + size, size, c -> { c.prefill = size; c.connectionTimeoutMs = 60_000; c.validate = false; })) {
                    LongAdder waitNs = new LongAdder(), queryNs = new LongAdder();
                    ExecutorService ex = Executors.newFixedThreadPool(16);
                    CountDownLatch go = new CountDownLatch(1);
                    List<Future<?>> fs = new ArrayList<>();
                    for (int th = 0; th < 16; th++) fs.add(ex.submit(() -> {
                        go.await();
                        for (int i = 0; i < 10; i++) {
                            long t1 = System.nanoTime();
                            try (Connection c = p.getConnection()) {
                                long t2 = System.nanoTime();
                                one(c, w[1]);
                                queryNs.add(System.nanoTime() - t2);
                                waitNs.add(t2 - t1);
                            }
                        }
                        return null;
                    }));
                    long t = System.nanoTime();
                    go.countDown();
                    for (Future<?> f : fs) f.get();
                    double total = (System.nanoTime() - t) / 1e6;
                    ex.shutdown();
                    System.out.printf("  %s 풀 %2d개: 전체 %5.0f ms, 초당 %5.0f건, 연결 기다림 평균 %5.1f ms, 질의 시간 평균 %5.1f ms%n",
                            w[0], size, total, 160 / (total / 1000), waitNs.sum() / 1e6 / 160, queryNs.sum() / 1e6 / 160);
                }
            }
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void poolDeadlock() throws Exception {
        System.out.println("\n⑦ 풀 교착 — 스레드 2개가 각자 연결 1개를 쥔 채 '별도 트랜잭션'용 연결을 1개 더 빌림 (기다림 한도 500ms)");
        for (int size : new int[] { 2, 3 }) {
            try (MiniPool p = pool("nested" + size, size, c -> c.connectionTimeoutMs = 500)) {
                CyclicBarrier both = new CyclicBarrier(2);
                ExecutorService ex = Executors.newFixedThreadPool(2);
                List<Future<String>> fs = new ArrayList<>();
                for (int th = 1; th <= 2; th++) {
                    int id = th;
                    fs.add(ex.submit(() -> {
                        try (Connection outer = p.getConnection()) {
                            both.await();                                   // 둘 다 바깥 연결을 쥔 상태에서
                            try (Connection inner = p.getConnection()) { one(inner, "SELECT 1"); sleep(100); return "스레드" + id + " 안쪽 연결 얻음"; }
                            catch (SQLException e) { return "스레드" + id + " " + err(e); }
                        }
                    }));
                }
                System.out.println("  풀 " + size + "개:");
                for (Future<String> f : fs) System.out.println("    " + f.get());
                ex.shutdown();
            }
        }
    }
}
