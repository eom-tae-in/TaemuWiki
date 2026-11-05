import java.sql.*;
import java.util.*;
import java.util.concurrent.*;

/** TxLab이 H2와 미니 PostgreSQL 드라이버를 클래스 경로에 올려 띄우는 자식 프로그램. 같은 시나리오를 두 데이터베이스에서 돌려요. */
public class TxChild {
    interface Db { String name(); Connection open() throws SQLException; }
    static final Db H2 = new Db() {
        public String name() { return "H2"; }
        public Connection open() throws SQLException {
            Connection c = DriverManager.getConnection("jdbc:h2:mem:tx;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000", "sa", "");
            return c;
        }
    };
    static final Db PG = new Db() {
        public String name() { return "PostgreSQL"; }
        public Connection open() throws SQLException { Properties p = new Properties(); p.setProperty("user", "test"); return DriverManager.getConnection("jdbc:minipg://127.0.0.1:54329/postgres", p); }
    };
    static final ExecutorService POOL = Executors.newCachedThreadPool();
    static final int[] LEVELS = { Connection.TRANSACTION_READ_UNCOMMITTED, Connection.TRANSACTION_READ_COMMITTED, Connection.TRANSACTION_REPEATABLE_READ, Connection.TRANSACTION_SERIALIZABLE };

    public static void main(String[] args) throws Exception {
        atomicity();
        for (Db db : List.of(H2, PG)) dirtyRead(db);
        for (Db db : List.of(H2, PG)) nonRepeatable(db);
        for (Db db : List.of(H2, PG)) phantom(db);
        for (Db db : List.of(H2, PG)) lostUpdate(db);
        for (Db db : List.of(H2, PG)) writeSkew(db);
        for (Db db : List.of(H2, PG)) afterError(db);
        POOL.shutdownNow();
    }

    // ── 도우미 ───────────────────────────────────────────────────────
    static void exec(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement()) { st.execute(sql); } }
    static String one(Connection c, String sql) throws SQLException { try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getString(1); } }
    static Connection tx(Db db, int level) throws SQLException { Connection c = db.open(); c.setTransactionIsolation(level); c.setAutoCommit(false); return c; }
    static String lv(int l) { return switch (l) { case 1 -> "READ UNCOMMITTED"; case 2 -> "READ COMMITTED"; case 4 -> "REPEATABLE READ"; default -> "SERIALIZABLE"; }; }
    static void reset(Db db, String... sql) throws SQLException { try (Connection c = db.open()) { for (String s : sql) exec(c, s); } }
    static String err(SQLException e) { return "오류 " + e.getSQLState() + " (" + (e.getMessage() == null ? "" : e.getMessage().split("[\n;]")[0]) + ")"; }

    // ① ------------------------------------------------------------------
    static void atomicity() throws Exception {
        System.out.println("① 원자성 — 계좌 이체 중간에 실패하면 (H2)");
        String[] init = { "DROP TABLE IF EXISTS acct", "CREATE TABLE acct(name VARCHAR(10) PRIMARY KEY, balance INT)", "INSERT INTO acct VALUES ('A', 100), ('B', 0)" };
        reset(H2, init);
        try (Connection c = H2.open()) {
            try { exec(c, "UPDATE acct SET balance = balance - 30 WHERE name = 'A'"); throw new IllegalStateException("이체 중 장애"); }
            catch (IllegalStateException e) { }
            System.out.println("  autoCommit=true(기본): A에서 30을 뺀 뒤 장애 → A=" + one(c, "SELECT balance FROM acct WHERE name='A'") + ", B=" + one(c, "SELECT balance FROM acct WHERE name='B'") + "  ← 30원이 사라짐");
        }
        reset(H2, init);
        try (Connection c = H2.open()) {
            c.setAutoCommit(false);
            try { exec(c, "UPDATE acct SET balance = balance - 30 WHERE name = 'A'"); throw new IllegalStateException("이체 중 장애"); }
            catch (IllegalStateException e) { c.rollback(); }
            c.setAutoCommit(true);
            System.out.println("  트랜잭션 + rollback:           A=" + one(c, "SELECT balance FROM acct WHERE name='A'") + ", B=" + one(c, "SELECT balance FROM acct WHERE name='B'") + "  ← 전부 아니면 전무");
            exec(c, "CREATE TABLE ord(id INT PRIMARY KEY)");
            exec(c, "CREATE TABLE line(ord INT, item VARCHAR(10) NOT NULL)");
            c.setAutoCommit(false);
            exec(c, "INSERT INTO ord VALUES (1)");
            Savepoint sp = c.setSavepoint("line");
            try { exec(c, "INSERT INTO line VALUES (1, NULL)"); } catch (SQLException e) { c.rollback(sp); }
            exec(c, "INSERT INTO line VALUES (1, '대체 품목')");
            c.commit();
            System.out.println("  세이브포인트: 주문 1건 + 실패한 품목만 되돌리고 대체 품목 → 주문 " + one(c, "SELECT count(*) FROM ord") + "건, 품목 " + one(c, "SELECT count(*) FROM line") + "개");
        }
    }

    // ② ------------------------------------------------------------------
    static void dirtyRead(Db db) throws Exception {
        if (db == H2) System.out.println("\n② 더티 리드 — A가 999로 바꾸고 아직 커밋 안 함, B가 읽음, A는 결국 롤백");
        for (int level : LEVELS) {
            reset(db, "DROP TABLE IF EXISTS acct", "CREATE TABLE acct(name VARCHAR(10) PRIMARY KEY, balance INT)", "INSERT INTO acct VALUES ('A', 100)");
            try (Connection a = tx(db, Connection.TRANSACTION_READ_COMMITTED); Connection b = tx(db, level)) {
                exec(a, "UPDATE acct SET balance = 999 WHERE name = 'A'");
                String seen = one(b, "SELECT balance FROM acct WHERE name = 'A'");
                a.rollback();
                b.rollback();
                System.out.printf("  %-10s %-16s B가 본 값 = %s%s%n", db.name(), lv(level), seen, seen.equals("999") ? "  ← 존재한 적 없는 값을 읽음" : "");
            }
        }
    }

    // ③ ------------------------------------------------------------------
    static void nonRepeatable(Db db) throws Exception {
        if (db == H2) System.out.println("\n③ 반복 불가능한 읽기 — B가 두 번 읽는 사이 A가 100 → 200으로 바꾸고 커밋");
        for (int level : LEVELS) {
            reset(db, "DROP TABLE IF EXISTS acct", "CREATE TABLE acct(name VARCHAR(10) PRIMARY KEY, balance INT)", "INSERT INTO acct VALUES ('A', 100)");
            try (Connection a = db.open(); Connection b = tx(db, level)) {
                String first = one(b, "SELECT balance FROM acct WHERE name = 'A'");
                exec(a, "UPDATE acct SET balance = 200 WHERE name = 'A'");
                String second = one(b, "SELECT balance FROM acct WHERE name = 'A'");
                b.commit();
                System.out.printf("  %-10s %-16s B: 첫 번째 %s → 두 번째 %s%s%n", db.name(), lv(level), first, second, first.equals(second) ? "  (같은 스냅샷)" : "  ← 같은 트랜잭션에서 값이 바뀜");
            }
        }
    }

    // ④ ------------------------------------------------------------------
    static void phantom(Db db) throws Exception {
        if (db == H2) System.out.println("\n④ 팬텀 — B가 '재고 있는 상품 수'를 두 번 세는 사이 A가 새 상품을 넣고 커밋");
        for (int level : LEVELS) {
            reset(db, "DROP TABLE IF EXISTS item", "CREATE TABLE item(id INT PRIMARY KEY, qty INT)", "INSERT INTO item VALUES (1, 5), (2, 0), (3, 7)");
            try (Connection a = db.open(); Connection b = tx(db, level)) {
                String first = one(b, "SELECT count(*) FROM item WHERE qty > 0");
                Future<String> f = POOL.submit(() -> { exec(a, "INSERT INTO item VALUES (4, 3)"); return "커밋"; });
                String ins;
                try { ins = f.get(1, TimeUnit.SECONDS); } catch (TimeoutException e) { ins = "B가 끝날 때까지 대기"; }
                String second = one(b, "SELECT count(*) FROM item WHERE qty > 0");
                b.commit();
                if (!f.isDone()) ins += " → " + f.get(5, TimeUnit.SECONDS);
                System.out.printf("  %-10s %-16s B: %s → %s  (A의 INSERT: %s)%n", db.name(), lv(level), first, second, ins);
            }
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void lostUpdate(Db db) throws Exception {
        if (db == H2) System.out.println("\n⑤ 갱신 손실 — 재고 10, A와 B가 각자 읽고(10) 1을 빼서(9) 저장");
        for (int level : LEVELS) {
            reset(db, "DROP TABLE IF EXISTS stock", "CREATE TABLE stock(id INT PRIMARY KEY, qty INT)", "INSERT INTO stock VALUES (1, 10)");
            try (Connection a = tx(db, level); Connection b = tx(db, level)) {
                int ra = Integer.parseInt(one(a, "SELECT qty FROM stock WHERE id = 1")), rb = Integer.parseInt(one(b, "SELECT qty FROM stock WHERE id = 1"));
                exec(a, "UPDATE stock SET qty = " + (ra - 1) + " WHERE id = 1");
                long t0 = System.nanoTime();
                Future<String> fb = POOL.submit(() -> { try { exec(b, "UPDATE stock SET qty = " + (rb - 1) + " WHERE id = 1"); b.commit(); return "성공"; } catch (SQLException e) { b.rollback(); return err(e); } });
                Thread.sleep(300);
                boolean waited = !fb.isDone();
                a.commit();
                String rbRes = fb.get(10, TimeUnit.SECONDS);
                long ms = (System.nanoTime() - t0) / 1_000_000;
                String fin;
                try (Connection c = db.open()) { fin = one(c, "SELECT qty FROM stock WHERE id = 1"); }
                System.out.printf("  %-10s %-16s B의 UPDATE: %s%s → %s, 최종 재고 %s%s%n", db.name(), lv(level), waited ? "A가 커밋할 때까지 대기(" + ms + "ms)" : "바로", "", rbRes, fin, fin.equals("9") && rbRes.equals("성공") ? "  ← 하나가 사라짐(기대 8)" : "");
            }
        }
        reset(db, "DROP TABLE IF EXISTS stock", "CREATE TABLE stock(id INT PRIMARY KEY, qty INT, version INT)", "INSERT INTO stock VALUES (1, 10, 0)");
        try (Connection a = tx(db, Connection.TRANSACTION_READ_COMMITTED); Connection b = tx(db, Connection.TRANSACTION_READ_COMMITTED)) {
            exec(a, "UPDATE stock SET qty = qty - 1 WHERE id = 1");
            Future<String> fb = POOL.submit(() -> { exec(b, "UPDATE stock SET qty = qty - 1 WHERE id = 1"); b.commit(); return "성공"; });
            Thread.sleep(200);
            a.commit();
            fb.get(10, TimeUnit.SECONDS);
            String fin;
            try (Connection c = db.open()) { fin = one(c, "SELECT qty FROM stock WHERE id = 1"); }
            System.out.printf("  %-10s 해결1 원자적 갱신 qty = qty - 1                → 최종 재고 %s%n", db.name(), fin);
        }
        reset(db, "UPDATE stock SET qty = 10, version = 0 WHERE id = 1");
        try (Connection a = db.open(); Connection b = db.open()) {
            String[] va = one(a, "SELECT qty || ',' || version FROM stock WHERE id = 1").split(","), vb = one(b, "SELECT qty || ',' || version FROM stock WHERE id = 1").split(",");
            int na, nb;
            try (Statement st = a.createStatement()) { na = st.executeUpdate("UPDATE stock SET qty = " + (Integer.parseInt(va[0]) - 1) + ", version = version + 1 WHERE id = 1 AND version = " + va[1]); }
            try (Statement st = b.createStatement()) { nb = st.executeUpdate("UPDATE stock SET qty = " + (Integer.parseInt(vb[0]) - 1) + ", version = version + 1 WHERE id = 1 AND version = " + vb[1]); }
            System.out.printf("  %-10s 해결2 낙관적 잠금(WHERE version = 읽은 값) → A 갱신 %d행, B 갱신 %d행 ← 0행이면 다시 읽고 재시도%n", db.name(), na, nb);
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void writeSkew(Db db) throws Exception {
        if (db == H2) System.out.println("\n⑥ 쓰기 왜곡 — 당직 의사 2명, '2명 이상이면 나는 빠져도 된다'를 A(alice)와 B(bob)가 동시에");
        for (int level : LEVELS) {
            reset(db, "DROP TABLE IF EXISTS duty", "CREATE TABLE duty(name VARCHAR(10) PRIMARY KEY, on_call BOOLEAN)", "INSERT INTO duty VALUES ('alice', TRUE), ('bob', TRUE)");
            try (Connection a = tx(db, level); Connection b = tx(db, level)) {
                String ca = one(a, "SELECT count(*) FROM duty WHERE on_call"), cb = one(b, "SELECT count(*) FROM duty WHERE on_call");
                String resA, resB;
                try { exec(a, "UPDATE duty SET on_call = FALSE WHERE name = 'alice'"); resA = "갱신"; } catch (SQLException e) { resA = err(e); }
                Future<String> fb = POOL.submit(() -> { try { exec(b, "UPDATE duty SET on_call = FALSE WHERE name = 'bob'"); return "갱신"; } catch (SQLException e) { return err(e); } });
                try { resB = fb.get(1, TimeUnit.SECONDS); } catch (TimeoutException e) { resB = null; }
                String commitA, commitB;
                try { a.commit(); commitA = "커밋"; } catch (SQLException e) { commitA = err(e); a.rollback(); }
                if (resB == null) resB = "대기 후 " + fb.get(10, TimeUnit.SECONDS);
                try { if (resB.endsWith("갱신")) { b.commit(); commitB = "커밋"; } else { b.rollback(); commitB = "롤백"; } } catch (SQLException e) { commitB = err(e); b.rollback(); }
                String fin;
                try (Connection c = db.open()) { fin = one(c, "SELECT count(*) FROM duty WHERE on_call"); }
                System.out.printf("  %-10s %-16s 둘 다 %s/%s명 확인 → A %s·%s, B %s·%s → 당직 %s명%s%n", db.name(), lv(level), ca, cb, resA, commitA, resB, commitB, fin, fin.equals("0") ? "  ← 규칙 깨짐" : "");
            }
        }
    }

    // ⑦ ------------------------------------------------------------------
    static void afterError(Db db) throws Exception {
        if (db == H2) System.out.println("\n⑦ 트랜잭션 안에서 문장 하나가 실패한 뒤 — 1 넣기, 1 또 넣기(중복), 2 넣기, commit");
        for (boolean savepoint : new boolean[] { false, true }) {
            reset(db, "DROP TABLE IF EXISTS t", "CREATE TABLE t(id INT PRIMARY KEY)");
            String dup, next;
            try (Connection c = tx(db, Connection.TRANSACTION_READ_COMMITTED)) {
                exec(c, "INSERT INTO t VALUES (1)");
                if (savepoint) exec(c, "SAVEPOINT s");
                try { exec(c, "INSERT INTO t VALUES (1)"); dup = "성공"; } catch (SQLException e) { dup = e.getSQLState(); if (savepoint) exec(c, "ROLLBACK TO SAVEPOINT s"); }
                try { exec(c, "INSERT INTO t VALUES (2)"); next = "성공"; } catch (SQLException e) { next = err(e); }
                c.commit();
            }
            String fin;
            try (Connection c = db.open()) { fin = one(c, "SELECT count(*) FROM t"); }
            System.out.printf("  %-10s %s  중복 %s → 다음 문장 %s → commit 뒤 남은 행 %s개%n", db.name(), savepoint ? "세이브포인트 사용" : "세이브포인트 없이", dup, next, fin);
        }
    }
}
