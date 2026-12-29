import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.function.Supplier;

/**
 * 27장 실습: 한 DB를 여러 지자체가 함께 써도 될까?
 *
 *   ./lab.sh java-lib                             드라이버 내려받기(한 번만)
 *   ./lab.sh java TenantLab mysql attack          값을 이어 붙인 SQL에 공격 입력을 넣어 봐요
 *   ./lab.sh java TenantLab pg    test            격리 시험을 실행해요
 *   ./lab.sh java TenantLab mysql mutants         지역 조건을 빠뜨린 구현을 시험이 잡아내는지 봐요
 *   ./lab.sh java TenantLab pg    rls             같은 실수를 행 수준 보안이 얼마나 막아 주는지 봐요
 *   ./lab.sh java TenantLab pg    pool            커넥션에 남은 지역 설정이 다음 요청으로 넘어가는지 봐요
 *   (끝에 --save를 붙이면 results/에 저장)
 *
 * 시험용 DB(dbtenant)와 계정(tenant_app, tenant_owner)을 새로 만들고 끝나면 지워요. 다른 실습 DB는 건드리지 않아요.
 */
public class TenantLab {

    record Rental(String id, String rider, String state, Integer fee) {
        @Override public String toString() { return id + " " + rider + " " + (fee == null ? state : "%,d원".formatted(fee)); }
    }
    /** 로그인할 때 서버가 확인해 둔 사람. 지역은 요청이 아니라 여기서 꺼내요 */
    record Staff(String loginId, String tenantId) {}
    static class NotFound extends RuntimeException {}

    // ------------------------------------------------------------------ 지역별 대여 서비스

    // #region service
    static final String RENTAL =
            "SELECT rental_id, rider_id, ride_state, fee_krw FROM rental ";

    static class RentalService {
        /** 대여 상세. 다른 지역의 번호면 "없는 번호"와 똑같이 답해요 */
        Rental detail(Staff me, String askedTenant, String rentalId) {
            // 주소에 적힌 지역은 견주기만 하고, 조건에는 쓰지 않아요
            if (!askedTenant.equals(me.tenantId())) throw new NotFound();
            return one(RENTAL + "WHERE tenant_id = ? AND rental_id = ?",
                    me, me.tenantId(), rentalId);
        }
        /** 대여소 하나의 대여 목록 */
        List<Rental> atStation(Staff me, String stationId) {
            return list(RENTAL
                    + "WHERE tenant_id = ? AND station_id = ? ORDER BY rental_id",
                    me, me.tenantId(), stationId);
        }
        /** 이용자나 대여소로 찾기. OR은 괄호로 묶어요 */
        List<Rental> search(Staff me, String riderId, String stationId) {
            return list(RENTAL + """
                    WHERE tenant_id = ? AND (rider_id = ? OR station_id = ?)
                    ORDER BY rental_id""", me, me.tenantId(), riderId, stationId);
        }
        /** 받은 돈. 조인 조건에도 지역이 들어가요 */
        long paid(Staff me, String rentalId) {
            return number("""
                    SELECT COALESCE(SUM(p.amount_krw), 0)
                    FROM rental r JOIN payment_attempt p
                      ON p.tenant_id = r.tenant_id AND p.rental_id = r.rental_id
                    WHERE r.tenant_id = ? AND r.rental_id = ?
                      AND p.pay_state = 'CAPTURED'""", me, me.tenantId(), rentalId);
        }
        /** 반납 처리. 바뀐 줄 수를 돌려줘요 */
        int close(Staff me, String rentalId, int fee) {
            return update("""
                    UPDATE rental SET ride_state = 'CLOSED', fee_krw = ?
                    WHERE tenant_id = ? AND rental_id = ? AND ride_state = 'OPEN'""",
                    me, fee, me.tenantId(), rentalId);
        }
        /** 대여소 이름. 자주 읽어서 메모리에 담아 둬요. 열쇠에 지역이 들어가요 */
        final Map<String, String> names = new HashMap<>();
        String stationName(Staff me, String stationId) {
            return names.computeIfAbsent(me.tenantId() + "/" + stationId, key ->
                    text("SELECT name_ko FROM station "
                            + "WHERE tenant_id = ? AND station_id = ?",
                            me, me.tenantId(), stationId));
        }
    }
    // #endregion

    // ------------------------------------------------------------------ 격리 시험

    static final Staff A = new Staff("kim@a", "A"), B = new Staff("lee@b", "B");
    interface Check { Object run(RentalService s, Ids b); }
    record Case(String id, String title, Object expected, Check check) {}
    /** B 지역 데이터의 번호. 같은 번호를 심거나(SAME), 겹치지 않는 번호를 심어요(OTHER) */
    record Ids(String rental, String open, String station, String rider) {}
    static final Ids SAME = new Ids("R02", "R06", "S1", "U1"), OTHER = new Ids("R92", "R96", "S9", "U9");

    // #region tests
    // b는 B 지역에 심은 번호예요. 같은 번호 또는 겹치지 않는 번호
    static final List<Case> CASES = List.of(
        new Case("G1", "A가 본 R02", "R02 U1 1,000원",
            (s, b) -> s.detail(A, "A", "R02")),
        new Case("G2", "A가 본 S1의 대여", "[R01, R02, R03, R07]",
            (s, b) -> ids(s.atStation(A, "S1"))),
        new Case("G3", "A가 U1 또는 S2로 찾기", "[R01, R02, R04, R05, R07]",
            (s, b) -> ids(s.search(A, "U1", "S2"))),
        new Case("G4", "A의 R02가 받은 돈", 1000L,
            (s, b) -> s.paid(A, "R02")),
        new Case("G5", "A가 R06을 반납한 뒤 B의 대여 중", 1,
            (s, b) -> { s.close(A, "R06", 1500); return openOf("B"); }),
        new Case("G6", "A가 본 뒤 B가 본 대여소 이름", "강변",
            (s, b) -> { s.stationName(A, "S1");
                        return s.stationName(B, b.station()); }),
        new Case("G7", "A가 주소에 B를 적어 B의 번호 요청", "없음",
            (s, b) -> orMissing(() -> s.detail(A, "B", b.rental()))),
        new Case("G8", "A가 B에만 있는 R77 요청", "없음",
            (s, b) -> orMissing(() -> s.detail(A, "A", "R77"))));
    // #endregion

    // #region mutants
    static final Map<String, Supplier<RentalService>> MUTANTS = new LinkedHashMap<>();
    static {
        MUTANTS.put("상세에 지역 조건이 없음", () -> new RentalService() {
            @Override Rental detail(Staff me, String asked, String id) {
                if (!asked.equals(me.tenantId())) throw new NotFound();
                return one("SELECT rental_id, rider_id, ride_state, fee_krw FROM rental WHERE rental_id = ? ORDER BY tenant_id DESC", me, id); } });
        MUTANTS.put("목록에 지역 조건이 없음", () -> new RentalService() {
            @Override List<Rental> atStation(Staff me, String st) {
                return list("SELECT rental_id, rider_id, ride_state, fee_krw FROM rental WHERE station_id = ? ORDER BY rental_id", me, st); } });
        MUTANTS.put("OR에 괄호가 없음", () -> new RentalService() {
            @Override List<Rental> search(Staff me, String rider, String st) {
                return list("SELECT rental_id, rider_id, ride_state, fee_krw FROM rental WHERE tenant_id = ? AND station_id = ? OR rider_id = ? ORDER BY rental_id",
                        me, me.tenantId(), st, rider); } });
        MUTANTS.put("조인 조건에 지역이 없음", () -> new RentalService() {
            @Override long paid(Staff me, String id) {
                return number("SELECT COALESCE(SUM(p.amount_krw), 0) FROM rental r JOIN payment_attempt p ON p.rental_id = r.rental_id AND p.pay_state = 'CAPTURED' WHERE r.tenant_id = ? AND r.rental_id = ?",
                        me, me.tenantId(), id); } });
        MUTANTS.put("UPDATE에 지역 조건이 없음", () -> new RentalService() {
            @Override int close(Staff me, String id, int fee) {
                return update("UPDATE rental SET ride_state = 'CLOSED', fee_krw = ? WHERE rental_id = ? AND ride_state = 'OPEN'", me, fee, id); } });
        MUTANTS.put("캐시 열쇠에 지역이 없음", () -> new RentalService() {
            @Override String stationName(Staff me, String st) {
                return names.computeIfAbsent(st, k -> text("SELECT name_ko FROM station WHERE tenant_id = ? AND station_id = ?", me, me.tenantId(), st)); } });
        MUTANTS.put("요청에 적힌 지역을 믿음", () -> new RentalService() {
            @Override Rental detail(Staff me, String asked, String id) { return super.detail(new Staff(me.loginId(), asked), asked, id); } });
    }
    // #endregion

    static List<String> ids(List<Rental> r) { return r.stream().map(Rental::id).toList(); }
    static Object orMissing(Supplier<?> s) { try { return s.get(); } catch (NotFound e) { return "없음"; } }

    /** 시험을 모두 돌려 틀린 것만 돌려줘요. 시험마다 데이터를 처음으로 되돌려요 */
    static Map<Case, Object> failures(Supplier<RentalService> make, Ids b) throws SQLException {
        Map<Case, Object> bad = new LinkedHashMap<>();
        for (Case c : CASES) {
            fill(b);
            Object got; try { got = c.check().run(make.get(), b); } catch (NotFound e) { got = "없음"; }
            if (!String.valueOf(got).equals(String.valueOf(c.expected()))) bad.put(c, got);
        }
        return bad;
    }

    static void test() throws SQLException {
        print("■ 격리 시험: 두 지역에 같은 번호를 심고 확인");
        Map<Case, Object> bad = failures(RentalService::new, SAME);
        for (Case c : CASES) print("  %s %s %s".formatted(bad.containsKey(c) ? "실패" : "통과", c.id(), pad(c.title(), 40)) + (bad.containsKey(c) ? bad.get(c) : c.expected()));
    }

    static void mutants() throws SQLException {
        print(pad("일부러 틀리게 만든 구현", 28) + pad("같은 번호를 심었을 때", 26) + "다른 번호를 심었을 때");
        int same = 0, other = 0;
        for (var m : MUTANTS.entrySet()) {
            var f = failures(m.getValue(), SAME); var g = failures(m.getValue(), OTHER);
            if (!f.isEmpty()) same++; if (!g.isEmpty()) other++;
            print(pad(m.getKey(), 28) + pad(caught(f), 26) + caught(g));
        }
        print(pad("찾아낸 구현", 28) + pad(same + " / " + MUTANTS.size(), 26) + other + " / " + MUTANTS.size());
        var f = failures(MUTANTS.get("조인 조건에 지역이 없음"), SAME);
        print(""); print("예: 조인 조건에 지역이 없을 때 " + f.keySet().iterator().next().title() + " = " + "%,d원".formatted((Long) f.values().iterator().next()));
    }
    static String caught(Map<Case, Object> f) { return f.isEmpty() ? "못 찾음" : "찾음 " + String.join(",", f.keySet().stream().map(Case::id).toList()); }

    static void rls() throws SQLException {
        if (mysql) { print("행 수준 보안은 PostgreSQL에만 있어요"); return; }
        print(pad("일부러 틀리게 만든 구현", 28) + pad("정책 끔", 14) + "정책 켬");
        int off = 0, on = 0;
        for (var m : MUTANTS.entrySet()) {
            policy = false; ddl("ALTER TABLE rental DISABLE ROW LEVEL SECURITY", "ALTER TABLE payment_attempt DISABLE ROW LEVEL SECURITY", "ALTER TABLE station DISABLE ROW LEVEL SECURITY");
            boolean a = failures(m.getValue(), SAME).isEmpty();
            policy = true; ddl("ALTER TABLE rental ENABLE ROW LEVEL SECURITY", "ALTER TABLE payment_attempt ENABLE ROW LEVEL SECURITY", "ALTER TABLE station ENABLE ROW LEVEL SECURITY");
            boolean b = failures(m.getValue(), SAME).isEmpty();
            if (!a) off++; if (!b) on++;
            print(pad(m.getKey(), 28) + pad(a ? "안 샘" : "샘", 14) + (b ? "안 샘" : "샘"));
        }
        print(pad("지역이 섞인 구현", 28) + pad(off + " / " + MUTANTS.size(), 14) + on + " / " + MUTANTS.size());
    }

    // ------------------------------------------------------------------ SQL 삽입

    // #region attack
    static final String FIND = "SELECT tenant_id, rental_id, fee_krw FROM rental "
            + "WHERE tenant_id = 'A' AND rental_id = ";

    /** 값을 SQL 글자에 이어 붙여요. 절대 이렇게 쓰지 마세요 */
    static List<String> glued(Connection c, String rentalId) throws SQLException {
        try (Statement s = c.createStatement();
             ResultSet rs = s.executeQuery(FIND + "'" + rentalId + "'")) {
            return rows(rs);
        }
    }
    /** 값을 따로 보내요. 드라이버와 DB가 이 값을 SQL로 해석하지 않아요 */
    static List<String> bound(Connection c, String rentalId) throws SQLException {
        try (PreparedStatement p = c.prepareStatement(FIND + "?")) {
            p.setString(1, rentalId);
            try (ResultSet rs = p.executeQuery()) { return rows(rs); }
        }
    }
    // #endregion
    static List<String> rows(ResultSet rs) throws SQLException {
        List<String> r = new ArrayList<>();
        while (rs.next()) r.add(rs.getString(1) + "·" + rs.getString(2) + "·" + rs.getString(3));
        return r;
    }
    static final Map<String, String> INPUTS = new LinkedHashMap<>();
    static {
        INPUTS.put("평범한 입력", "R02");
        INPUTS.put("조건을 무너뜨리는 입력", "R02' OR '1'='1");
        INPUTS.put("다른 표를 붙이는 입력", "x' UNION SELECT login_id, secret_hash, 0 FROM staff -- ");
        INPUTS.put("문장을 하나 더 넣는 입력", "R02'; UPDATE rental SET fee_krw = 0 WHERE rental_id = 'R77' -- ");
    }
    interface Query { List<String> run(Connection c, String v) throws SQLException; }
    static void attack() throws SQLException {
        for (var in : INPUTS.entrySet()) {
            print("■ " + in.getKey()); print("    " + in.getValue());
            for (var q : List.<Map.Entry<String, Query>>of(Map.entry("이어 붙이기", TenantLab::glued), Map.entry("따로 보내기", TenantLab::bound))) {
                fill(SAME);
                String r;
                try (Connection c = app()) {
                    List<String> got = q.getValue().run(c, in.getValue());
                    long leak = got.stream().filter(x -> !x.startsWith("A·")).count();
                    r = got.size() + "줄" + (leak > 0 ? ", A가 아닌 줄 " + leak : "") + (got.isEmpty() ? "" : ": " + String.join(" ", got.stream().filter(x -> leak == 0 || !x.startsWith("A·")).limit(3).toList()));
                } catch (SQLException e) { r = "오류 " + e.getSQLState() + " " + e.getMessage().split("\n")[0].replaceAll("(.{46}).*", "$1…"); }
                print("  " + q.getKey() + "  " + r);
                if (in.getValue().contains("UPDATE")) print("    이때 B·R77의 요금: " + scalar("SELECT fee_krw FROM rental WHERE tenant_id = 'B' AND rental_id = 'R77'") + "원");
            }
        }
        print("■ 정렬할 열 이름을 ?로 보내면");
        fill(SAME);
        String sql = "SELECT rental_id, fee_krw FROM rental WHERE tenant_id = 'A' AND ride_state = 'CLOSED' ORDER BY ";
        try (Connection c = app(); PreparedStatement p = c.prepareStatement(sql + "?")) {
            p.setString(1, "fee_krw");
            try (ResultSet rs = p.executeQuery()) { List<String> f = new ArrayList<>(); while (rs.next()) f.add(rs.getString(2)); print("  ORDER BY ?        " + f); }
        } catch (SQLException e) { print("  ORDER BY ?        오류 " + e.getMessage().split("\n")[0]); }
        try (Connection c = app(); PreparedStatement p = c.prepareStatement(sql + orderBy("요금순")); ResultSet rs = p.executeQuery()) {
            List<String> f = new ArrayList<>(); while (rs.next()) f.add(rs.getString(2)); print("  허용 목록에서 고름  " + f);
        }
    }
    // #region orderby
    static final Map<String, String> SORTS = Map.of(
            "요금순", "fee_krw, rental_id", "시작순", "started_utc, rental_id");
    static String orderBy(String asked) {
        String cols = SORTS.get(asked);     // 목록에 있는 글자만 SQL에 들어가요
        if (cols == null) throw new IllegalArgumentException("없는 정렬: " + asked);
        return cols;
    }
    // #endregion

    // ------------------------------------------------------------------ 커넥션에 남은 설정

    // #region pool
    /** 요청 하나. 지역을 정하는 코드를 빠뜨리면 tenant가 null이에요 */
    static String request(HikariDataSource pool, String tenant, boolean onlyThisTx)
            throws SQLException {
        try (Connection c = pool.getConnection()) {
            c.setAutoCommit(false);
            if (tenant != null) {
                try (var p = c.prepareStatement(
                        "SELECT set_config('app.tenant_id', ?, ?)")) {
                    p.setString(1, tenant);
                    p.setBoolean(2, onlyThisTx);  // true면 이 트랜잭션에서만
                    p.execute();
                }
            }
            String seen = countRentals(c);        // 지역 조건 없는 SELECT COUNT(*)
            c.commit();
            return seen;                          // 커넥션은 풀로 돌아가요
        }
    }
    // #endregion
    static String countRentals(Connection c) throws SQLException {
        try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery("SELECT COALESCE(MIN(tenant_id), '없음') || ' ' || COUNT(*) || '줄' FROM rental")) { rs.next(); return rs.getString(1); }
    }
    static void pool() throws SQLException {
        if (mysql) { print("행 수준 보안은 PostgreSQL에만 있어요"); return; }
        fill(SAME);
        ddl("ALTER TABLE rental ENABLE ROW LEVEL SECURITY");
        for (boolean local : new boolean[]{false, true}) {
            HikariConfig h = new HikariConfig(); h.setJdbcUrl(url("dbtenant")); h.setUsername("tenant_app"); h.setPassword("lab"); h.setMaximumPoolSize(1);
            try (HikariDataSource p = new HikariDataSource(h)) {
                print(local ? "■ 이 트랜잭션에서만 유지되게 정함" : "■ 커넥션에 계속 남게 정함");
                print("  요청 1 (A로 정함)           본 것: " + request(p, "A", local));
                print("  요청 2 (정하는 걸 빠뜨림)   본 것: " + request(p, null, local));
            }
        }
    }

    // ------------------------------------------------------------------ 데이터베이스 도우미

    static boolean mysql, policy;
    static String url(String db) { return mysql ? "jdbc:mysql://127.0.0.1:13306/" + db : "jdbc:postgresql://127.0.0.1:15432/" + db; }
    static Connection admin(String db) throws SQLException { return DriverManager.getConnection(url(db), mysql ? "root" : "postgres", "lab"); }
    static Connection app() throws SQLException { return DriverManager.getConnection(url("dbtenant"), "tenant_app", "lab"); }
    static void ddl(String... sql) throws SQLException { try (Connection c = admin("dbtenant"); Statement s = c.createStatement()) { for (String q : sql) s.execute(q); } }
    static String scalar(String sql) throws SQLException { try (Connection c = admin("dbtenant"); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) { return rs.next() ? rs.getString(1) : null; } }
    static int openOf(String t) { try { return Integer.parseInt(scalar("SELECT COUNT(*) FROM rental WHERE tenant_id = '" + t + "' AND ride_state = 'OPEN'")); } catch (SQLException e) { throw new IllegalStateException(e); } }

    interface Work<T> { T run(PreparedStatement p) throws SQLException; }
    static <T> T in(Staff me, String sql, Object[] args, Work<T> w) {
        try (Connection c = app()) {
            c.setAutoCommit(false);
            // 정책을 켰으면 로그인한 사람의 지역을 이 트랜잭션에만 알려 줘요
            if (policy) try (PreparedStatement p = c.prepareStatement("SELECT set_config('app.tenant_id', ?, true)")) { p.setString(1, me.tenantId()); p.execute(); }
            try (PreparedStatement p = c.prepareStatement(sql)) {
                for (int i = 0; i < args.length; i++) p.setObject(i + 1, args[i]);
                T r = w.run(p); c.commit(); return r;
            }
        } catch (SQLException e) { throw new IllegalStateException(e); }
    }
    static List<Rental> list(String sql, Staff me, Object... a) {
        return in(me, sql, a, p -> { List<Rental> r = new ArrayList<>(); try (ResultSet rs = p.executeQuery()) {
            while (rs.next()) { int f = rs.getInt(4); r.add(new Rental(rs.getString(1), rs.getString(2), rs.getString(3), rs.wasNull() ? null : f)); } } return r; });
    }
    static Rental one(String sql, Staff me, Object... a) { List<Rental> r = list(sql, me, a); if (r.isEmpty()) throw new NotFound(); return r.get(0); }
    static String text(String sql, Staff me, Object... a) { return in(me, sql, a, p -> { try (ResultSet rs = p.executeQuery()) { return rs.next() ? rs.getString(1) : null; } }); }
    static long number(String sql, Staff me, Object... a) { return Long.parseLong(text(sql, me, a)); }
    static int update(String sql, Staff me, Object... a) { return in(me, sql, a, PreparedStatement::executeUpdate); }

    static void create() throws Exception {
        drop();
        try (Connection c = admin(mysql ? "" : "postgres"); Statement s = c.createStatement()) { s.execute("CREATE DATABASE dbtenant"); }
        String base = Files.readString(Path.of("sql/base_a.sql")).replaceAll("(?m)^--.*$", "");
        for (String q : base.split(";")) if (q.contains("CREATE TABLE")) ddl(q);
        ddl("CREATE TABLE staff (login_id VARCHAR(20) PRIMARY KEY, tenant_id VARCHAR(8) NOT NULL, secret_hash VARCHAR(80) NOT NULL)");
        if (mysql) ddl("CREATE USER tenant_app IDENTIFIED BY 'lab'", "GRANT SELECT, INSERT, UPDATE ON dbtenant.* TO tenant_app");
        else ddl("CREATE ROLE tenant_owner", "CREATE ROLE tenant_app LOGIN PASSWORD 'lab'",
                "ALTER TABLE station OWNER TO tenant_owner", "ALTER TABLE rental OWNER TO tenant_owner", "ALTER TABLE payment_attempt OWNER TO tenant_owner",
                "GRANT SELECT, INSERT, UPDATE ON ALL TABLES IN SCHEMA public TO tenant_app",
                "CREATE POLICY p ON station USING (tenant_id = current_setting('app.tenant_id', true))",
                "CREATE POLICY p ON rental USING (tenant_id = current_setting('app.tenant_id', true))",
                "CREATE POLICY p ON payment_attempt USING (tenant_id = current_setting('app.tenant_id', true))");
    }
    static void drop() throws SQLException {
        try (Connection c = admin(mysql ? "" : "postgres"); Statement s = c.createStatement()) {
            s.execute("DROP DATABASE IF EXISTS dbtenant" + (mysql ? "" : " WITH (FORCE)"));
            s.execute(mysql ? "DROP USER IF EXISTS tenant_app" : "DROP ROLE IF EXISTS tenant_app");
            if (!mysql) s.execute("DROP ROLE IF EXISTS tenant_owner");
        }
    }
    /** 실습 A의 데이터에 B 지역의 대여를 더 심어요 */
    static void fill(Ids b) throws SQLException {
        try (Connection c = admin("dbtenant"); Statement s = c.createStatement()) {
            for (String t : List.of("payment_attempt", "rental", "station", "staff")) s.executeUpdate("DELETE FROM " + t);
            String base; try { base = Files.readString(Path.of("sql/base_a.sql")); } catch (Exception e) { throw new IllegalStateException(e); }
            for (String q : base.replaceAll("(?m)^--.*$", "").split(";")) if (q.contains("INSERT INTO")) s.executeUpdate(q);
            s.executeUpdate("DELETE FROM payment_attempt WHERE tenant_id = 'B'"); s.executeUpdate("DELETE FROM rental WHERE tenant_id = 'B'"); s.executeUpdate("DELETE FROM station WHERE tenant_id = 'B'");
            s.executeUpdate("INSERT INTO station VALUES ('B', '%s', '강변')".formatted(b.station()));
            s.executeUpdate("INSERT INTO rental VALUES ('B', '%1$s', '%3$s', '%4$s', '2026-05-17 15:00:00', 'CLOSED', 8000), ('B', '%2$s', '%3$s', '%4$s', '2026-05-18 06:00:00', 'OPEN', NULL), ('B', 'R77', '%3$s', '%4$s', '2026-05-18 07:00:00', 'CLOSED', 3000)"
                    .formatted(b.rental(), b.open(), b.station(), b.rider()));
            s.executeUpdate("INSERT INTO payment_attempt VALUES ('B', 'P02', '%s', 'CAPTURED', 8000)".formatted(b.rental()));
            s.executeUpdate("INSERT INTO staff VALUES ('kim@a', 'A', 'hash-of-kim'), ('lee@b', 'B', 'hash-of-lee')");
        }
    }

    // ------------------------------------------------------------------ 실행

    static final StringBuilder out = new StringBuilder();
    static void print(String s) { s = s.stripTrailing(); System.out.println(s); out.append(s).append('\n'); }
    static String pad(String s, int n) {
        int w = s.codePoints().map(c -> c >= 0x1100 && c <= 0xFFDC && c != 0x2014 ? 2 : 1).sum();
        return s + " ".repeat(Math.max(0, n - w));
    }
    public static void main(String[] args) throws Exception {
        List<String> a = new ArrayList<>(List.of(args)); boolean save = a.remove("--save");
        if (a.size() != 2) { System.out.println("쓰는 법: ./lab.sh java TenantLab mysql|pg attack|test|mutants|rls|pool [--save]"); return; }
        mysql = a.get(0).equals("mysql");
        create();
        try {
            try (Connection c = admin("dbtenant")) { print((mysql ? "MySQL " : "PostgreSQL ") + c.getMetaData().getDatabaseProductVersion().split(" ")[0]); }
            switch (a.get(1)) { case "attack" -> attack(); case "test" -> test(); case "mutants" -> mutants(); case "rls" -> rls(); case "pool" -> pool(); default -> print("없는 이름: " + a.get(1)); }
        } finally { drop(); }
        if (save) Files.writeString(Path.of("results/tenant_%s.%s.txt".formatted(a.get(1), a.get(0))), out);
    }
}
