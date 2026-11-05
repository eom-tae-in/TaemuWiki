import java.sql.*;
import java.util.*;

/** PreparedLab이 H2와 미니 PostgreSQL 드라이버를 클래스 경로에 올려 띄우는 자식 프로그램. */
public class PreparedChild {
    public static void main(String[] args) throws Exception {
        try (Connection h2 = DriverManager.getConnection("jdbc:h2:mem:shop", "sa", "")) {
            setup(h2);
            login(h2);
            whatCannotBind(h2);
            like(h2);
            speed(h2);
        }
        wire();
    }

    static void setup(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE users(name VARCHAR(30) PRIMARY KEY, pw VARCHAR(30))");
            st.execute("INSERT INTO users VALUES ('admin', 'S3cret!'), ('kim', 'pass1'), ('O''Brien', 'irish')");
            st.execute("CREATE TABLE items(id INT PRIMARY KEY, name VARCHAR(30), price INT)");
            st.execute("INSERT INTO items VALUES (1, '50% 할인 쿠폰', 0), (2, '500원 스티커', 500), (3, '자바 책', 19900), (4, '50_세트', 5000)");
        }
    }

    // ① ------------------------------------------------------------------
    static int loginByConcat(Connection c, String name, String pw) throws SQLException {
        String sql = "SELECT count(*) FROM users WHERE name = '" + name + "' AND pw = '" + pw + "'";
        System.out.println("    만들어진 SQL: " + sql);
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(sql)) { rs.next(); return rs.getInt(1); }
    }

    static int loginPrepared(Connection c, String name, String pw) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM users WHERE name = ? AND pw = ?")) {
            ps.setString(1, name);
            ps.setString(2, pw);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getInt(1); }
        }
    }

    static void login(Connection c) throws SQLException {
        System.out.println("① 로그인 확인 — 문자열 이어 붙이기 vs PreparedStatement (연습용 메모리 DB)");
        String[][] cases = { { "kim", "pass1", "정상 로그인" }, { "kim", "wrong", "틀린 암호" }, { "admin' --", "아무거나", "암호 확인을 주석으로 지우는 입력" }, { "O'Brien", "irish", "이름에 작은따옴표가 있는 정상 회원" } };
        for (String[] t : cases) {
            System.out.println("  [" + t[2] + "] 이름=" + t[0] + ", 암호=" + t[1]);
            String concat;
            try { concat = "일치 " + loginByConcat(c, t[0], t[1]) + "행"; } catch (SQLException e) { concat = e.getClass().getSimpleName() + " SQLState " + e.getSQLState(); }
            System.out.println("    이어 붙이기 → " + concat + "   |   PreparedStatement → 일치 " + loginPrepared(c, t[0], t[1]) + "행");
        }
    }

    // ③ ------------------------------------------------------------------
    static void whatCannotBind(Connection c) throws SQLException {
        System.out.println("\n③ 매개변수가 될 수 없는 것 — 이름과 키워드");
        try (PreparedStatement ps = c.prepareStatement("SELECT name FROM items ORDER BY ?")) {
            ps.setString(1, "price");
            List<String> r = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); System.out.println("  H2: ORDER BY ? 에 'price' → " + r); }
            catch (SQLException e) { System.out.println("  H2: ORDER BY ? 에 'price' → " + e.getClass().getSimpleName() + " SQLState " + e.getSQLState() + "  ← H2는 이 자리의 값을 '열 번호'로 바꾸려다 실패"); }
        }
        try { c.prepareStatement("SELECT * FROM ?"); }
        catch (SQLException e) { System.out.println("  FROM ? → " + e.getClass().getSimpleName() + " SQLState " + e.getSQLState() + "  ← 표 이름은 문장 구조라 매개변수 불가"); }
        Map<String, String> allowed = Map.of("가격", "price", "이름", "name");
        String userChoice = "가격", dir = "내림";
        String sql = "SELECT name FROM items ORDER BY " + allowed.getOrDefault(userChoice, "id") + (dir.equals("내림") ? " DESC" : " ASC");
        List<String> r = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); }
        System.out.println("  허용 목록으로 고른 정렬(" + sql.substring(sql.indexOf("ORDER")) + ") → " + r);
        List<Integer> ids = List.of(1, 3);
        String in = "SELECT name FROM items WHERE id IN (" + String.join(",", Collections.nCopies(ids.size(), "?")) + ")";
        try (PreparedStatement ps = c.prepareStatement(in)) {
            for (int i = 0; i < ids.size(); i++) ps.setInt(i + 1, ids.get(i));
            List<String> got = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) got.add(rs.getString(1)); }
            System.out.println("  IN 목록은 개수만큼 ? 를 만들어서: " + in + " → " + got + ", ParameterMetaData 개수 " + ps.getParameterMetaData().getParameterCount());
        }
    }

    // ④ ------------------------------------------------------------------
    static List<String> search(Connection c, String sql, String arg) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, arg);
            List<String> r = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); }
            return r;
        }
    }

    static void like(Connection c) throws SQLException {
        System.out.println("\n④ LIKE — 매개변수 안의 %와 _는 여전히 와일드카드");
        String input = "50%";
        System.out.println("  사용자가 \"50%\"로 시작하는 상품을 검색: LIKE ? || '%'  → " + search(c, "SELECT name FROM items WHERE name LIKE ? || '%' ORDER BY id", input));
        String escaped = input.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        System.out.println("  %·_를 \\로 이스케이프 + ESCAPE '\\'          → " + search(c, "SELECT name FROM items WHERE name LIKE ? || '%' ESCAPE '\\' ORDER BY id", escaped));
        System.out.println("  \"50_\" 그대로 → " + search(c, "SELECT name FROM items WHERE name LIKE ? || '%' ORDER BY id", "50_") + ", 이스케이프 → "
                + search(c, "SELECT name FROM items WHERE name LIKE ? || '%' ESCAPE '\\' ORDER BY id", "50\\_"));
    }

    // ⑤ ------------------------------------------------------------------
    static void speed(Connection c) throws SQLException {
        System.out.println("\n⑤ 같은 모양에 값만 다른 질의 20000번 (H2, id = 0~19999)");
        for (int round = 0; round < 2; round++) {
            long t0 = System.nanoTime();
            try (Statement st = c.createStatement()) {
                for (int i = 0; i < 20000; i++) try (ResultSet rs = st.executeQuery("SELECT price FROM items WHERE id = " + i)) { rs.next(); }
            }
            long concat = System.nanoTime() - t0;
            t0 = System.nanoTime();
            try (PreparedStatement ps = c.prepareStatement("SELECT price FROM items WHERE id = ?")) {
                for (int i = 0; i < 20000; i++) { ps.setInt(1, i); try (ResultSet rs = ps.executeQuery()) { rs.next(); } }
            }
            long prepared = System.nanoTime() - t0;
            if (round == 1) System.out.printf("  매번 새 SQL 글자(Statement) %.0f ms vs 한 번 준비하고 값만 바꿈(PreparedStatement) %.0f ms%n", concat / 1e6, prepared / 1e6);
        }
    }

    // ② ------------------------------------------------------------------
    static void wire() throws Exception {
        System.out.println("\n② 선 위에서 보면 — 미니 드라이버로 진짜 PostgreSQL에 같은 입력 \"admin' --\"");
        Properties p = new Properties();
        p.setProperty("user", "test");
        p.setProperty("trace", "true");
        try (Connection c = DriverManager.getConnection("jdbc:minipg://127.0.0.1:54329/postgres", p)) {
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE users(name text PRIMARY KEY, pw text)");
                st.execute("INSERT INTO users VALUES ('kim', 'pass1'), ('admin', 'S3cret!')");
            }
            mini.PgWire w = c.unwrap(mini.PgWire.class);
            try (PreparedStatement ps = c.prepareStatement("SELECT name FROM users ORDER BY ?")) {
                ps.setString(1, "name");
                List<String> r = new ArrayList<>();
                try (ResultSet rs = ps.executeQuery()) { while (rs.next()) r.add(rs.getString(1)); }
                System.out.println("  (③ 이어서) PostgreSQL: ORDER BY $1 에 'name' → " + r + "  ← 모든 행에 같은 글자 상수 'name'으로 정렬 = 정렬 안 됨(넣은 순서 그대로)");
            }
            String name = "admin' --", pw = "아무거나";
            w.trace.clear();
            try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT count(*) FROM users WHERE name = '" + name + "' AND pw = '" + pw + "'")) {
                rs.next();
                System.out.println("  [Statement — SQL 글자 하나에 값이 섞여서 감] 일치 " + rs.getInt(1) + "행");
                w.trace.forEach(s -> System.out.println("    " + s));
            }
            w.trace.clear();
            try (PreparedStatement ps = c.prepareStatement("SELECT count(*) FROM users WHERE name = ? AND pw = ?")) {
                ps.setString(1, name);
                ps.setString(2, pw);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    System.out.println("  [PreparedStatement — 문장(Parse)과 값(Bind)이 다른 메시지로] 일치 " + rs.getInt(1) + "행");
                    w.trace.forEach(s -> System.out.println("    " + s));
                }
            }
        }
    }
}
