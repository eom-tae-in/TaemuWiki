import java.io.*;
import java.net.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import jdbc.*;
import mapper.MiniMapper;
import mapper.MiniMapper.Param;
import mapper.MiniMapper.Select;
import model.*;
import orm.Session;

/** OrmLab이 H2, 미니 PostgreSQL 드라이버, 실습용 미니 JdbcTemplate·매퍼·ORM을 클래스 경로에 올려 띄우는 자식 프로그램. */
public class OrmChild {
    static final String PG = "jdbc:minipg://127.0.0.1:54329/postgres", PG_SLOW = "jdbc:minipg://127.0.0.1:54330/postgres";

    public interface MemberMapper {
        @Select("SELECT id, name, team_id FROM member WHERE id = #{id}")
        MemberRow findById(@Param("id") long id);

        @Select("SELECT id, name, team_id FROM member WHERE team_id = #{team} ORDER BY ${sort}")
        List<MemberRow> byTeam(@Param("team") long team, @Param("sort") String sort);
    }

    public static void main(String[] args) throws Exception {
        try (DelayProxy proxy = new DelayProxy(54330, 54329, 500_000)) {
            for (String db : List.of("H2", "PG")) try (Connection c = open(db)) { setup(c); }
            fourWays();
            translation();
            placeholders();
            persistenceContext();
            nPlusOne();
            outsideSession();
        }
    }

    // ── 도우미 ───────────────────────────────────────────────────────
    static Connection open(String db) throws SQLException {
        if (db.equals("H2")) return DriverManager.getConnection("jdbc:h2:mem:orm;DB_CLOSE_DELAY=-1", "sa", "");
        Properties p = new Properties();
        p.setProperty("user", "test");
        return DriverManager.getConnection(db.equals("PG") ? PG : PG_SLOW, p);
    }

    static void setup(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("DROP TABLE IF EXISTS member");
            st.execute("DROP TABLE IF EXISTS team");
            st.execute("CREATE TABLE team(id BIGINT PRIMARY KEY, name VARCHAR(40))");
            st.execute("CREATE TABLE member(id BIGINT PRIMARY KEY, name VARCHAR(40), team_id BIGINT REFERENCES team(id))");
        }
        c.setAutoCommit(false);
        try (PreparedStatement t = c.prepareStatement("INSERT INTO team VALUES (?, ?)"); PreparedStatement m = c.prepareStatement("INSERT INTO member VALUES (?, ?, ?)")) {
            for (long i = 1; i <= 20; i++) { t.setLong(1, i); t.setString(2, "팀" + i); t.addBatch(); }
            t.executeBatch();
            for (long i = 1; i <= 100; i++) { m.setLong(1, i); m.setString(2, "회원" + i); m.setLong(3, (i - 1) / 5 + 1); m.addBatch(); }
            m.executeBatch();
        }
        c.commit();
        c.setAutoCommit(true);
    }

    static void show(SqlLog log) { for (String s : log.executed) System.out.println("      SQL: " + s); log.clear(); }

    // ① ------------------------------------------------------------------
    static void fourWays() throws Exception {
        System.out.println("① 회원 3번을 읽는 네 가지 방법 (H2) — 실행된 SQL 기록");
        SqlLog log = new SqlLog();
        try (Connection raw = open("H2")) {
            Connection c = log.wrap(raw);
            MemberRow a;
            try (PreparedStatement ps = c.prepareStatement("SELECT id, name, team_id FROM member WHERE id = ?")) {   // 순수 JDBC
                ps.setLong(1, 3);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); a = new MemberRow(rs.getLong("id"), rs.getString("name"), rs.getLong("team_id")); }
            }
            System.out.println("  순수 JDBC      → " + a); show(log);

            MiniJdbcTemplate jdbc = new MiniJdbcTemplate(MiniJdbcTemplate.single(c));
            MemberRow b = jdbc.queryForObject("SELECT id, name, team_id FROM member WHERE id = ?",
                    (rs, i) -> new MemberRow(rs.getLong("id"), rs.getString("name"), rs.getLong("team_id")), 3L);
            System.out.println("  JdbcTemplate식 → " + b); show(log);

            MemberRow m = MiniMapper.create(MemberMapper.class, c).findById(3);
            System.out.println("  매퍼(MyBatis식) → " + m); show(log);

            Session s = new Session(c, 1);
            Member e = s.find(Member.class, 3);
            System.out.println("  ORM(JPA식)     → Member[id=" + e.id + ", name=" + e.name + ", teamId=" + e.teamId + "]  (엔티티 객체)"); show(log);
        }
    }

    // ② ------------------------------------------------------------------
    static void translation() throws Exception {
        System.out.println("\n② 예외 번역 — 같은 실수를 두 데이터베이스에서, JdbcTemplate식으로");
        for (String db : List.of("H2", "PG")) {
            try (Connection c = open(db)) {
                MiniJdbcTemplate jdbc = new MiniJdbcTemplate(MiniJdbcTemplate.single(c));
                for (String[] sql : new String[][] { { "INSERT INTO team VALUES (1, '중복')", "이미 있는 키" }, { "SELEC 1", "문법 오류" }, { "INSERT INTO member VALUES (999, '유령', 777)", "없는 팀" } }) {
                    try { jdbc.update(sql[0]); }
                    catch (DataAccessException e) {
                        SQLException se = (SQLException) e.getCause();
                        System.out.printf("  %-10s %-10s → %-36s SQLState %s, 데이터베이스 오류 코드 %d%n", db.equals("H2") ? "H2" : "PostgreSQL", sql[1], e.getClass().getSimpleName(), e.sqlState(), se.getErrorCode());
                    }
                }
            }
        }
    }

    // ③ ------------------------------------------------------------------
    static void placeholders() throws Exception {
        System.out.println("\n③ 매퍼의 #{} 와 ${} (H2)");
        try (Connection c = open("H2")) {
            MemberMapper mm = MiniMapper.create(MemberMapper.class, c);
            List<MemberRow> r = mm.byTeam(2, "name DESC");
            System.out.println("  정렬 'name DESC' → SQL: " + MiniMapper.lastSql + "  → " + r.stream().map(MemberRow::name).toList());
            try { mm.byTeam(2, "없는열"); }
            catch (MiniMapper.MapperException e) { System.out.println("  정렬 '없는열'    → SQL: " + MiniMapper.lastSql + "  → " + e.getCause().getClass().getSimpleName() + " " + ((SQLException) e.getCause()).getSQLState() + "  ← 입력이 SQL 문법의 일부가 됨"); }
        }
    }

    // ④ ------------------------------------------------------------------
    static void persistenceContext() throws Exception {
        System.out.println("\n④ 영속성 컨텍스트 (H2) — 같은 Session 안에서 (끝나면 롤백)");
        SqlLog log = new SqlLog();
        try (Connection raw = open("H2")) {
            raw.setAutoCommit(false);
            Session s = new Session(log.wrap(raw), 1);
            Team t1 = s.find(Team.class, 1);
            Team again = s.find(Team.class, 1);
            System.out.println("  find(Team, 1) 두 번 → SQL " + log.count() + "번, 같은 객체? " + (t1 == again)); log.clear();
            List<Team> all = s.findAll(Team.class);
            System.out.println("  findAll(Team) → " + all.size() + "개, 그 안의 1번 팀도 같은 객체? " + (all.get(0) == t1) + ", SQL " + log.count() + "번"); log.clear();
            t1.name = "새 이름";
            System.out.println("  t1.name = \"새 이름\" (아직 SQL " + log.count() + "번) → flush():"); s.flush(); show(log);
            s.flush();
            System.out.println("  바뀐 게 없을 때 flush() → SQL " + log.count() + "번");
            s.persist(new Member(999L, "신입", 1L));
            System.out.println("  persist(new Member(999)) → SQL " + log.count() + "번 (쓰기 지연) → flush():"); s.flush(); show(log);
            raw.rollback();
        }
    }

    // ⑤ ------------------------------------------------------------------
    static void nPlusOne() throws Exception {
        System.out.println("\n⑤ N+1 — 팀 20개를 읽고 팀마다 회원 수를 셈 (회원 100명)");
        for (String db : List.of("H2", "PG_SLOW")) {
            for (String way : List.of("지연 로딩", "배치 페치 10", "join fetch")) {
                SqlLog log = new SqlLog();
                try (Connection raw = open(db)) {
                    Session s = new Session(log.wrap(raw), way.startsWith("배치") ? 10 : 1);
                    long t = System.nanoTime();
                    List<Team> teams = way.equals("join fetch") ? s.findAllFetch(Team.class, "members") : s.findAll(Team.class);
                    int members = 0;
                    for (Team team : teams) members += team.members.size();
                    long ms = (System.nanoTime() - t) / 1_000_000;
                    System.out.printf("  %-12s %-10s SQL %2d번, 회원 %d명, %4d ms   예) %s%n", db.equals("H2") ? "H2" : "PG(늦춘 연결)", way, log.count(), members, ms,
                            log.executed.get(log.count() - 1).replaceAll("SELECT (p\\.id AS p_id).*? FROM", "SELECT $1, … FROM"));
                }
            }
        }
    }

    // ⑥ ------------------------------------------------------------------
    static void outsideSession() throws Exception {
        System.out.println("\n⑥ 세션이 닫힌 뒤 컬렉션에 손대면 (H2)");
        try (Connection c = open("H2")) {
            Session s = new Session(c, 1);
            List<Team> lazy = s.findAll(Team.class);
            Session s2 = new Session(c, 1);
            List<Team> fetched = s2.findAllFetch(Team.class, "members");
            s.close();
            s2.close();
            try { System.out.println("  지연 로딩으로 읽은 팀 → 회원 " + lazy.get(0).members.size() + "명"); }
            catch (Session.LazyInitializationException e) { System.out.println("  지연 로딩으로 읽은 팀 → LazyInitializationException: " + e.getMessage()); }
            System.out.println("  join fetch로 읽은 팀   → 회원 " + fetched.get(0).members.size() + "명 (이미 채워져 있음)");
        }
    }

    // ── 왕복 지연 흉내 (23-06과 같음) ──────────────────────────────────────────
    static final class DelayProxy implements AutoCloseable {
        final ServerSocket server;
        final ExecutorService pool = Executors.newCachedThreadPool(r -> { Thread t = new Thread(r); t.setDaemon(true); return t; });

        DelayProxy(int listen, int target, long delayNanos) throws IOException {
            server = new ServerSocket(listen, 50, InetAddress.getLoopbackAddress());
            pool.submit(() -> {
                while (!server.isClosed()) {
                    Socket client = server.accept(), upstream = new Socket(InetAddress.getLoopbackAddress(), target);
                    client.setTcpNoDelay(true); upstream.setTcpNoDelay(true);
                    pipe(client, upstream, delayNanos);
                    pipe(upstream, client, delayNanos);
                }
                return null;
            });
        }

        void pipe(Socket from, Socket to, long delayNanos) {
            record Chunk(long due, byte[] data) {}
            BlockingQueue<Chunk> q = new LinkedBlockingQueue<>();
            pool.submit(() -> {
                byte[] buf = new byte[64 * 1024];
                try (InputStream in = from.getInputStream()) {
                    for (int n; (n = in.read(buf)) > 0; ) q.put(new Chunk(System.nanoTime() + delayNanos, Arrays.copyOf(buf, n)));
                } catch (IOException ignored) { }
                q.put(new Chunk(0, null));
                return null;
            });
            pool.submit(() -> {
                try (OutputStream out = to.getOutputStream()) {
                    for (Chunk ch; (ch = q.take()).data() != null; ) {
                        long wait = ch.due() - System.nanoTime();
                        if (wait > 0) java.util.concurrent.locks.LockSupport.parkNanos(wait);
                        out.write(ch.data());
                        out.flush();
                    }
                } catch (IOException ignored) { }
                try { from.close(); to.close(); } catch (IOException ignored) { }
                return null;
            });
        }

        @Override public void close() throws IOException { server.close(); pool.shutdownNow(); }
    }
}
