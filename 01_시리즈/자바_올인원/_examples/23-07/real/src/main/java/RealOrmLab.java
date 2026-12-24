import jakarta.persistence.OptimisticLockException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.sql.DataSource;
import net.ttddyy.dsproxy.support.ProxyDataSourceBuilder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.mapping.Environment;
import org.apache.ibatis.session.SqlSession;
import org.apache.ibatis.session.SqlSessionFactory;
import org.apache.ibatis.session.SqlSessionFactoryBuilder;
import org.apache.ibatis.transaction.jdbc.JdbcTransactionFactory;
import org.h2.jdbcx.JdbcDataSource;
import org.hibernate.Hibernate;
import org.hibernate.LazyInitializationException;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.postgresql.ds.PGSimpleDataSource;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;

/** 23-07 ⑦~⑬ 진짜 스프링 JDBC · MyBatis · Hibernate: mvn -q compile exec:exec */
public class RealOrmLab {
    static final List<String> LOG = new ArrayList<>();       // 실제로 데이터베이스에 보낸 문장

    public record MemberRow(long id, String name, long teamId) {}
    public static class MemberBean {
        public Long id; public String name; public Long teamId;
        @Override public String toString() { return "id=" + id + ", name=" + name + ", teamId=" + teamId; }
    }

    public interface MemberMapper {
        @Select("SELECT id, name, team_id FROM member WHERE id = #{id}") MemberRow findById(@Param("id") long id);
        @Select("SELECT id, name, team_id FROM member WHERE id = #{id}") MemberBean findBean(@Param("id") long id);
        @Select("SELECT id, name, team_id FROM member WHERE team_id = #{team} ORDER BY ${sort}") List<MemberBean> byTeam(@Param("team") long team, @Param("sort") String sort);
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("org.jboss.logging.provider", "slf4j");      // Hibernate 로그를 slf4j로
        JdbcDataSource h2raw = new JdbcDataSource();
        h2raw.setURL("jdbc:h2:mem:lab;DB_CLOSE_DELAY=-1");
        DataSource h2 = logged(h2raw);
        schema(h2raw);
        try (SessionFactory sf = hibernate(h2, "0", "0")) {
            LOG.clear();
            sameQuery(h2, sf);
            translation(h2raw);
            mybatis(h2);
            context(sf);
            nPlusOne(h2, sf);
            lazy(sf);
        }
        batchInsert(h2);
        System.exit(0);
    }

    // ⑦ ------------------------------------------------------------------
    static void sameQuery(DataSource ds, SessionFactory sf) {
        System.out.println("⑦ 회원 3번을 읽는 네 가지 방법 — 진짜 라이브러리 (H2)");
        String q = "SELECT id, name, team_id FROM member WHERE id = ?";
        show("JdbcTemplate", new JdbcTemplate(ds).queryForObject(q, (rs, i) -> new MemberRow(rs.getLong("id"), rs.getString("name"), rs.getLong("team_id")), 3L));
        show("JdbcClient  ", JdbcClient.create(ds).sql("SELECT id, name, team_id FROM member WHERE id = :id").param("id", 3).query(MemberRow.class).single());
        try (SqlSession s = myBatis(ds, true).openSession()) { show("MyBatis     ", s.getMapper(MemberMapper.class).findById(3)); }
        try (Session s = sf.openSession()) { Entities.Member m = s.find(Entities.Member.class, 3L); show("Hibernate   ", m.name + " (엔티티), team의 진짜 클래스 " + m.team.getClass().getSimpleName().replaceAll("\\$Hibernate.*", "\\$HibernateProxy…") + ", 불러왔나? " + Hibernate.isInitialized(m.team)); }
        try { JdbcClient.create(ds).sql("SELECT id, name, team_id FROM member WHERE id = :id").param("id", -1).query(MemberRow.class).single(); }
        catch (EmptyResultDataAccessException e) { System.out.println("  없는 회원을 single()로 → " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        LOG.clear();
    }

    static void show(String name, Object r) {
        System.out.println("  " + name + " → " + r);
        LOG.forEach(l -> System.out.println("      SQL: " + l));
        LOG.clear();
    }

    // ⑧ ------------------------------------------------------------------
    static void translation(DataSource h2) throws Exception {
        System.out.println("\n⑧ 스프링의 예외 번역 — 같은 실수를 두 데이터베이스에서");
        try (PgDocker pg = PgDocker.start()) {
            PGSimpleDataSource pgds = new PGSimpleDataSource();
            pgds.setURL(PgDocker.URL);
            pgds.setUser(PgDocker.USER);
            pgds.setPassword(PgDocker.PASSWORD);
            schema(pgds);
            for (var e : List.of(new Object[] {"H2        ", h2}, new Object[] {"PostgreSQL", pgds})) {
                JdbcTemplate jdbc = new JdbcTemplate((DataSource) e[1]);
                attempt(e[0] + " 이미 있는 키", () -> jdbc.update("INSERT INTO team (id, name) VALUES (1, '또 1번')"));
                attempt(e[0] + " 문법 오류   ", () -> jdbc.queryForList("SELEC * FROM team"));
                attempt(e[0] + " 없는 팀     ", () -> jdbc.update("INSERT INTO member (id, name, team_id) VALUES (9999, '?', 777)"));
                attempt(e[0] + " NULL 이름   ", () -> jdbc.update("INSERT INTO team (id, name) VALUES (500, NULL)"));
                if (e[1] == pgds) {
                    jdbc.execute("CREATE TABLE slow AS SELECT 1");
                    attempt(e[0] + " 질의 시간초과", () -> { JdbcTemplate t = new JdbcTemplate(pgds); t.setQueryTimeout(1); t.queryForList("SELECT pg_sleep(3)"); });
                }
            }
        }
    }

    static void attempt(String name, Runnable r) {
        try { r.run(); System.out.println("  " + name + " → 성공?!"); }
        catch (DataAccessException e) {
            SQLException s = (SQLException) e.getCause();
            System.out.printf("  %s → %-32s 원인 %s, SQLState %s, 오류 코드 %d%n", name, e.getClass().getSimpleName(), s.getClass().getSimpleName(), s.getSQLState(), s.getErrorCode());
        }
    }

    // ⑨ ------------------------------------------------------------------
    static void mybatis(DataSource ds) {
        System.out.println("\n⑨ MyBatis — #{}와 ${}, 그리고 열 이름 맞추기");
        for (String sort : new String[] {"name DESC", "없는열", "(SELECT count(*) FROM team, team t2)"}) {
            try (SqlSession s = myBatis(ds, true).openSession()) {
                String r;
                try { r = s.getMapper(MemberMapper.class).byTeam(1, sort).stream().map(b -> b.name).toList().toString(); }
                catch (org.apache.ibatis.exceptions.PersistenceException e) { r = e.getClass().getSimpleName() + ", 원인 " + e.getCause().getClass().getSimpleName() + " " + ((SQLException) e.getCause()).getSQLState(); }
                show("정렬 '" + sort + "'", r);
            }
        }
        for (boolean camel : new boolean[] {false, true}) try (SqlSession s = myBatis(ds, camel).openSession()) { System.out.println("  mapUnderscoreToCamelCase=" + camel + " → " + s.getMapper(MemberMapper.class).findBean(3)); }
        LOG.clear();
        try (SqlSession s = myBatis(ds, true).openSession()) {
            MemberMapper m = s.getMapper(MemberMapper.class);
            System.out.println("  같은 SqlSession에서 같은 조회 두 번 → 같은 객체? " + (m.findBean(3) == m.findBean(3)) + ", SQL " + LOG.size() + "번 (MyBatis에도 1차 캐시가 있어요)");
        }
        LOG.clear();
    }

    static SqlSessionFactory myBatis(DataSource ds, boolean camel) {
        var cfg = new org.apache.ibatis.session.Configuration(new Environment("lab", new JdbcTransactionFactory(), ds));
        cfg.setMapUnderscoreToCamelCase(camel);
        cfg.addMapper(MemberMapper.class);
        return new SqlSessionFactoryBuilder().build(cfg);
    }

    // ⑩ ------------------------------------------------------------------
    static void context(SessionFactory sf) {
        System.out.println("\n⑩ Hibernate의 영속성 컨텍스트 — 실제로 나간 SQL (끝나면 롤백)");
        inTx(sf, s -> {
            var a = s.find(Entities.Member.class, 3L);
            var b = s.find(Entities.Member.class, 3L);
            System.out.println("  find 두 번 → SQL " + LOG.size() + "번, 같은 객체? " + (a == b));
            LOG.clear();
            a.name = "새 이름";
            System.out.println("  name만 바꿈 → SQL " + LOG.size() + "번, flush():");
            s.flush();
            dump();
            s.flush();
            System.out.println("  바뀐 게 없을 때 flush() → SQL " + LOG.size() + "번");
        });
        inTx(sf, s -> {
            s.find(Entities.MemberDynamic.class, 3L).name = "새 이름";
            LOG.clear();
            System.out.println("  @DynamicUpdate를 붙이면:");
            s.flush();
            dump();
        });
        inTx(sf, s -> {
            var m = new Entities.Member();
            m.id = 999L;
            m.name = "새 회원";
            s.persist(m);
            System.out.println("  persist(직접 정한 id) → SQL " + LOG.size() + "번, 이어서 JPQL로 회원 수를 세면:");
            long n = s.createSelectionQuery("select count(m) from Member m", Long.class).getSingleResult();
            dump();
            System.out.println("      센 결과 " + n + " (새 회원 포함)");
            s.persist(new Entities.LogIdentity());
            System.out.println("  persist(IDENTITY 키) → SQL " + LOG.size() + "번이 바로 나감: " + LOG.getFirst());
        });
        sf.inTransaction(s -> { var acc = new Entities.Account(); acc.id = 1L; acc.balance = 100; s.persist(acc); });
        LOG.clear();
        try {
            sf.inTransaction(s1 -> {
                var mine = s1.find(Entities.Account.class, 1L);
                sf.inTransaction(s2 -> s2.find(Entities.Account.class, 1L).balance -= 10);
                mine.balance -= 30;
                LOG.clear();
            });
        } catch (OptimisticLockException e) {
            System.out.println("  @Version — 그사이 다른 트랜잭션이 고쳤다면:");
            dump();
            System.out.println("      " + e.getClass().getSimpleName() + ", 남은 잔액 " + sf.fromTransaction(s -> s.find(Entities.Account.class, 1L).balance));
        }
        LOG.clear();
    }

    static void inTx(SessionFactory sf, Consumer<Session> work) {
        try (Session s = sf.openSession()) { LOG.clear(); var tx = s.beginTransaction(); work.accept(s); tx.rollback(); LOG.clear(); }
    }

    static void dump() { LOG.forEach(l -> System.out.println("      SQL: " + l)); LOG.clear(); }

    // ⑪ ------------------------------------------------------------------
    static void nPlusOne(DataSource ds, SessionFactory sf) {
        System.out.println("\n⑪ N+1 — 팀 20개, 회원 100명, 팀마다 회원 수 세기");
        teams(sf, "지연 로딩", "select t from Team t order by t.id", 0);
        try (SessionFactory batch = hibernate(ds, "10", "0")) { teams(batch, "default_batch_fetch_size=10", "select t from Team t order by t.id", 0); }
        teams(sf, "join fetch", "select t from Team t join fetch t.members order by t.id", 0);
        teams(sf, "join fetch + setMaxResults(5)", "select t from Team t join fetch t.members order by t.id ", 5);      // 끝의 빈칸 = 처음 실행하는 JPQL
        teams(sf, "제한 없이 먼저 실행했던 JPQL에 setMaxResults(5)", "select t from Team t join fetch t.members order by t.id", 5);
        try (Session s = sf.openSession()) {
            LOG.clear();
            int n = s.createSelectionQuery("select m from MemberEager m", Entities.MemberEager.class).getResultList().size();
            System.out.println("  EAGER @ManyToOne 목록 조회 → 회원 " + n + "명, SQL " + LOG.size() + "번 (team은 손도 안 댔어요), 두 번째 SQL:");
            System.out.println("      " + LOG.get(1));
            LOG.clear();
        }
    }

    static void teams(SessionFactory sf, String name, String jpql, int page) {
        try (Session s = sf.openSession()) {
            LOG.clear();
            var q = s.createSelectionQuery(jpql, Entities.Team.class);
            if (page > 0) q.setMaxResults(page);
            List<Entities.Team> ts = q.getResultList();
            int total = 0;
            for (var t : ts) total += t.members.size();
            System.out.println("  " + name + " → 팀 " + ts.size() + "개, 회원 " + total + "명, SQL " + LOG.size() + "번, 마지막 SQL:");
            System.out.println("      " + LOG.getLast());
            LOG.clear();
        }
    }

    // ⑫ ------------------------------------------------------------------
    static void lazy(SessionFactory sf) {
        System.out.println("\n⑫ 세션이 닫힌 뒤 컬렉션에 손대면");
        Entities.Team t;
        try (Session s = sf.openSession()) { t = s.find(Entities.Team.class, 1L); }
        try { t.members.size(); } catch (LazyInitializationException e) { System.out.println("  " + e.getClass().getSimpleName() + ": " + e.getMessage()); }
        LOG.clear();
    }

    // ⑬ ------------------------------------------------------------------
    static void batchInsert(DataSource ds) {
        System.out.println("\n⑬ INSERT 100개 — hibernate.jdbc.batch_size=50일 때 데이터베이스로 보낸 횟수");
        try (SessionFactory sf = hibernate(ds, "0", "50")) {
            LOG.clear();
            sf.inTransaction(s -> { for (int i = 0; i < 100; i++) s.persist(new Entities.LogIdentity()); });
            System.out.println("  IDENTITY → " + LOG.size() + "번, 첫 번째: " + LOG.getFirst());
            LOG.clear();
            sf.inTransaction(s -> { for (int i = 0; i < 100; i++) s.persist(new Entities.LogSequence()); });
            System.out.println("  SEQUENCE(allocationSize 50) → " + LOG.size() + "번:");
            dump();
        }
    }

    // 준비 ---------------------------------------------------------------
    static DataSource logged(DataSource raw) {
        return ProxyDataSourceBuilder.create(raw).afterQuery((exec, queries) -> LOG.add(queries.getFirst().getQuery() + (exec.isBatch() ? "  ← 배치 " + exec.getBatchSize() + "개" : ""))).build();
    }

    static SessionFactory hibernate(DataSource ds, String batchFetch, String jdbcBatch) {
        Configuration cfg = new Configuration();
        for (Class<?> c : Entities.class.getDeclaredClasses()) cfg.addAnnotatedClass(c);
        cfg.setProperty("hibernate.default_batch_fetch_size", batchFetch).setProperty("hibernate.jdbc.batch_size", jdbcBatch);
        cfg.getProperties().put("jakarta.persistence.nonJtaDataSource", ds);
        return cfg.buildSessionFactory();
    }

    static void schema(DataSource ds) throws SQLException {
        try (Connection c = ds.getConnection(); Statement st = c.createStatement()) {
            for (String q : new String[] {
                    "CREATE TABLE team (id BIGINT PRIMARY KEY, name VARCHAR(50) NOT NULL)",
                    "CREATE TABLE member (id BIGINT PRIMARY KEY, name VARCHAR(50), email VARCHAR(50), team_id BIGINT REFERENCES team(id))",
                    "CREATE TABLE account (id BIGINT PRIMARY KEY, balance INT NOT NULL, version INT NOT NULL)",
                    "CREATE TABLE log_identity (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, msg VARCHAR(10))",
                    "CREATE TABLE log_sequence (id BIGINT PRIMARY KEY, msg VARCHAR(10))",
                    "CREATE SEQUENCE log_seq INCREMENT BY 50"}) st.execute(q);
            for (int i = 1; i <= 20; i++) st.execute("INSERT INTO team VALUES (" + i + ", '팀" + i + "')");
            for (int i = 1; i <= 100; i++) st.execute("INSERT INTO member VALUES (" + i + ", '회원" + i + "', 'm" + i + "@shop', " + ((i - 1) / 5 + 1) + ")");
        }
    }
}
