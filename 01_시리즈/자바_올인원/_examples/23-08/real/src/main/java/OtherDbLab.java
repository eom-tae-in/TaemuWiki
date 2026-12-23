import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * PostgreSQL에서 본 함정이 MySQL·Oracle에서는 어떻게 다른지 진짜 서버로 확인해요. (도커 필요)
 *  ⑥ 글자 수 한도(23-08)  ⑦ REPEATABLE READ에서의 갱신 손실(23-04)  ⑧ fetchSize(23-06)
 * 실행: mvn -q compile exec:exec     컨테이너는 끝나면 스스로 지워요
 */
public class OtherDbLab {
    static final List<String> STARTED = new ArrayList<>();

    static String sh(String... cmd) throws Exception {
        Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
        String out = new String(p.getInputStream().readAllBytes()).strip();
        if (p.waitFor() != 0) throw new IllegalStateException(String.join(" ", cmd) + " → " + out);
        return out;
    }

    /** 이미지를 띄우고, 컨테이너 안 포트가 연결된 이 컴퓨터의 포트를 돌려줘요 */
    static int start(String image, int port, String... env) throws Exception {
        String name = "java-lab-" + UUID.randomUUID();
        List<String> cmd = new ArrayList<>(List.of("docker", "run", "-d", "--rm", "--name", name, "-p", "127.0.0.1::" + port));
        for (String e : env) { cmd.add("-e"); cmd.add(e); }
        cmd.add(image);
        sh(cmd.toArray(String[]::new));
        STARTED.add(name);
        String mapped = sh("docker", "port", name, String.valueOf(port));
        return Integer.parseInt(mapped.lines().findFirst().orElseThrow().replaceAll(".*:", ""));
    }

    static Connection connect(String url, String user, String pw) throws Exception {
        SQLException last = null;
        for (int i = 0; i < 180; i++) {
            try { return DriverManager.getConnection(url, user, pw); }
            catch (SQLException e) { last = e; Thread.sleep(1000); }
        }
        throw last;
    }

    static void exec(Connection c, String... sqls) throws SQLException {
        try (Statement s = c.createStatement()) { for (String q : sqls) s.execute(q); }
    }

    static String one(Connection c, String sql) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet r = s.executeQuery(sql)) { r.next(); return r.getString(1); }
    }

    static void insert(Connection c, String label, String table, String value) throws SQLException {
        try (PreparedStatement p = c.prepareStatement("INSERT INTO " + table + " VALUES (?)")) {
            p.setString(1, value);
            p.executeUpdate();
            System.out.println("  " + label + " ← " + value + " (length " + value.length() + ")  들어감");
        } catch (SQLException e) {
            System.out.println("  " + label + " ← " + value + " (length " + value.length() + ")  실패 " + e.getErrorCode() + ": " + e.getMessage().lines().findFirst().orElse(""));
        }
    }

    static long usedMb() throws InterruptedException {
        for (int i = 0; i < 3; i++) { System.gc(); Thread.sleep(50); }
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) >> 20;
    }

    public static void main(String[] args) throws Exception {
        try {
            int my = start("mysql:8.4", 3306, "MYSQL_ROOT_PASSWORD=pw", "MYSQL_DATABASE=lab");
            int ora = start("gvenzl/oracle-free:slim-faststart", 1521, "ORACLE_PASSWORD=pw", "APP_USER=lab", "APP_USER_PASSWORD=pw");
            String myUrl = "jdbc:mysql://127.0.0.1:" + my + "/lab?allowPublicKeyRetrieval=true&useSSL=false";
            String oraUrl = "jdbc:oracle:thin:@//127.0.0.1:" + ora + "/FREEPDB1";
            try (Connection m = connect(myUrl, "root", "pw"); Connection o = connect(oraUrl, "lab", "pw")) {
                System.out.println("서버: MySQL " + m.getMetaData().getDatabaseProductVersion() + " · Oracle " + one(o, "SELECT version_full FROM product_component_version WHERE ROWNUM = 1"));
                lengths(m, o);
                lostUpdate(myUrl);
                fetch(m, myUrl, o);
            }
        } finally {
            for (String n : STARTED) sh("docker", "rm", "-f", n);
        }
    }

    // ---------- ⑥ ----------
    static void lengths(Connection m, Connection o) throws SQLException {
        System.out.println("⑥ 다섯 글자짜리 열에 무엇이 들어가나");
        exec(m, "CREATE TABLE t4 (v VARCHAR(5)) CHARACTER SET utf8mb4", "CREATE TABLE t3 (v VARCHAR(5)) CHARACTER SET utf8mb3");
        System.out.println("  MySQL 새 표의 기본 문자 집합: " + one(m, "SELECT @@character_set_database"));
        insert(m, "MySQL VARCHAR(5) utf8mb4", "t4", "😀😀😀😀😀");
        insert(m, "MySQL VARCHAR(5) utf8mb4", "t4", "가나다라마바");
        insert(m, "MySQL VARCHAR(5) utf8mb3", "t3", "가나다라마");
        insert(m, "MySQL VARCHAR(5) utf8mb3", "t3", "😀");
        System.out.println("  Oracle 문자 집합: " + one(o, "SELECT value FROM nls_database_parameters WHERE parameter = 'NLS_CHARACTERSET'")
                + ", NLS_LENGTH_SEMANTICS: " + one(o, "SELECT value FROM nls_session_parameters WHERE parameter = 'NLS_LENGTH_SEMANTICS'"));
        exec(o, "CREATE TABLE b5 (v VARCHAR2(5))", "CREATE TABLE c5 (v VARCHAR2(5 CHAR))");
        insert(o, "Oracle VARCHAR2(5)      ", "b5", "가");
        insert(o, "Oracle VARCHAR2(5)      ", "b5", "가나");
        insert(o, "Oracle VARCHAR2(5 CHAR) ", "c5", "가나다라마");
        insert(o, "Oracle VARCHAR2(5 CHAR) ", "c5", "😀😀😀😀😀");
    }

    // ---------- ⑦ ----------
    static void lostUpdate(String url) throws Exception {
        System.out.println("⑦ MySQL REPEATABLE READ: A와 B가 재고 10을 함께 읽고, A가 먼저 9로 고쳐 커밋");
        for (String update : List.of("UPDATE stock SET qty = 9", "UPDATE stock SET qty = qty - 1")) {
            try (Connection a = connect(url, "root", "pw"); Connection b = connect(url, "root", "pw")) {
                exec(a, "DROP TABLE IF EXISTS stock", "CREATE TABLE stock (qty INT)", "INSERT INTO stock VALUES (10)");
                for (Connection c : List.of(a, b)) { c.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ); c.setAutoCommit(false); }
                one(a, "SELECT qty FROM stock");   // A와 B 모두 10을 읽음(B의 스냅샷이 여기서 정해져요)
                one(b, "SELECT qty FROM stock");
                exec(a, "UPDATE stock SET qty = 9");
                a.commit();
                String again = one(b, "SELECT qty FROM stock"), locked = one(b, "SELECT qty FROM stock FOR UPDATE");
                int rows;
                try (Statement s = b.createStatement()) { rows = s.executeUpdate(update); }
                String after = one(b, "SELECT qty FROM stock");
                b.commit();
                System.out.println("  A 커밋 뒤 B의 SELECT " + again + ", SELECT … FOR UPDATE " + locked
                        + " | B: " + update + " → 오류 없이 " + rows + "행 | 최종 " + one(a, "SELECT qty FROM stock") + " (B가 고친 뒤 본 값 " + after + ")");
            }
        }
    }

    // ---------- ⑧ ----------
    static void fetch(Connection m, String myUrl, Connection o) throws Exception {
        int n = 200_000;
        System.out.println("⑧ fetchSize — MySQL " + n + "행(행마다 200자)을 executeQuery한 직후 힙이 얼마나 늘었나");
        exec(m, "CREATE TABLE big (id INT PRIMARY KEY, body VARCHAR(200)) CHARACTER SET ascii", "SET SESSION cte_max_recursion_depth = 1000000",
                "INSERT INTO big WITH RECURSIVE s(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM s WHERE i < " + n + ") SELECT i, REPEAT('x', 200) FROM s");
        record Case(String label, String url, int size) { }
        for (Case c : List.of(new Case("기본                                   ", myUrl, 0),
                new Case("setFetchSize(500)만                    ", myUrl, 500),
                new Case("setFetchSize(Integer.MIN_VALUE)        ", myUrl, Integer.MIN_VALUE),
                new Case("useCursorFetch=true + setFetchSize(500)", myUrl + "&useCursorFetch=true", 500))) {
            try (Connection k = connect(c.url(), "root", "pw"); Statement s = k.createStatement()) {
                s.setFetchSize(c.size());
                long before = usedMb();
                try (ResultSet r = s.executeQuery("SELECT id, body FROM big")) {
                    long grown = usedMb() - before;
                    int rows = 0;
                    while (r.next()) rows++;
                    if (rows != n) throw new IllegalStateException("읽은 행 " + rows);
                    System.out.println("  " + c.label() + " +" + grown + "MB");
                }
            }
        }
        exec(o, "CREATE TABLE big AS SELECT LEVEL id, RPAD('x', 200, 'x') body FROM dual CONNECT BY LEVEL <= 10000");
        try (Connection sys = connect(o.getMetaData().getURL(), "system", "pw")) { exec(sys, "GRANT SELECT_CATALOG_ROLE TO lab"); }
        try (Connection k = connect(o.getMetaData().getURL(), "lab", "pw")) {   // 새 연결이라야 방금 준 역할이 켜져요
            System.out.println("  Oracle 10,000행을 끝까지 읽는 동안의 왕복 수");
            for (int size : new int[]{0, 100, 1000}) {
                try (Statement s = k.createStatement()) {
                    if (size > 0) s.setFetchSize(size);
                    long before = roundTrips(k);
                    int rows = 0;
                    try (ResultSet r = s.executeQuery("SELECT id, body FROM big")) { while (r.next()) rows++; }
                    if (rows != 10_000) throw new IllegalStateException("읽은 행 " + rows);
                    System.out.println("  fetchSize " + (size == 0 ? "기본" : size) + " → getFetchSize() " + s.getFetchSize() + ", 왕복 " + (roundTrips(k) - before) + "번");
                }
            }
        }
    }

    static long roundTrips(Connection k) throws SQLException {
        return Long.parseLong(one(k, "SELECT m.value FROM v$mystat m JOIN v$statname n ON n.statistic# = m.statistic# WHERE n.name = 'SQL*Net roundtrips to/from client'"));
    }
}
