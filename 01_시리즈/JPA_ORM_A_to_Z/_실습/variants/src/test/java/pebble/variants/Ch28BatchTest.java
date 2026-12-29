package pebble.variants;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 28장. 10만 행을 저장하면 왜 메모리가 늘어날까? */
class Ch28BatchTest {

    // #region entities
    @Entity(name = "Reading") static class Reading {   // 번호를 우리가 정해요
        @Id Long id;
        int amount;
        @Column(length = 200) String memo;
        Reading() {}
        Reading(long id) {
            this.id = id;
            this.amount = (int) (id % 1000);
            this.memo = "센서 기록 ".repeat(20);
        }
    }

    // DB가 INSERT할 때 번호를 정해요
    @Entity(name = "IdentityReading") static class IdentityReading {
        @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
        int amount;
    }

    // 번호를 50개씩 미리 받아요
    @Entity(name = "SequenceReading") static class SequenceReading {
        @Id @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "reading_seq")
        @SequenceGenerator(name = "reading_seq", allocationSize = 50) Long id;
        int amount;
    }
    // #endregion

    interface Readings extends JpaRepository<Reading, Long> {}

    @Test @DisplayName("300건을 넣을 때 SQL 호출이 몇 번인지는 ID 전략과 설정이 정한다")
    void statements() {
        Observation log = Observation.start("28-statements");
        log.line("%-34s %8s %8s %s", "300건 저장", "SELECT", "INSERT", "한 번에 보낸 행");
        count(log, "persist, 배치 없음", 0, Reading.class, em -> IntStream.range(0, 300).forEach(i -> em.persist(new Reading(i))));
        count(log, "persist, 배치 100", 100, Reading.class, em -> IntStream.range(0, 300).forEach(i -> em.persist(new Reading(i))));
        count(log, "persist IDENTITY, 배치 100", 100, IdentityReading.class, em -> IntStream.range(0, 300).forEach(i -> em.persist(new IdentityReading())));
        count(log, "persist SEQUENCE, 배치 100", 100, SequenceReading.class, em -> IntStream.range(0, 300).forEach(i -> em.persist(new SequenceReading())));
        count(log, "saveAll (번호를 직접 정함), 배치 100", 100, Reading.class, em ->
                new JpaRepositoryFactory(em).getRepository(Readings.class).saveAll(IntStream.range(0, 300).mapToObj(Reading::new).toList()));
        log.save();
    }

    private void count(Observation log, String name, int batchSize, Class<?> type, Consumer<EntityManager> work) {
        try (Variant v = Variant.of(Map.of("hibernate.jdbc.batch_size", batchSize), type)) {
            SqlTrace.clear();
            v.run(work);
            List<SqlTrace.Event> inserts = SqlTrace.events().stream().filter(e -> e.kind.equals("insert")).toList();
            String sizes = inserts.getFirst().binds.toString().contains("묶음") ? inserts.stream().map(e -> e.binds.getFirst().replace("묶음 ", "")).distinct().toList().toString() : "[1건]";
            // MySQL은 시퀀스를 표로 흉내 내서 번호를 받을 때 UPDATE도 보내요
            long extra = SqlTrace.count("update");
            log.line("%-34s %8d %8d %s%s", name, SqlTrace.count("select"), inserts.size(), sizes, extra > 0 ? " + 번호표 UPDATE " + extra : "");
        }
    }

    // --- 메모리와 속도를 잴 때는 관측 도구를 빼고 실제 풀을 써요 ----------------------------

    private static HikariDataSource plainPool(String option) {
        LabDb.Target t = option == null ? LabDb.target("pebble_variants") : LabDb.target("pebble_variants").with(option);
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(t.url());
        c.setUsername(t.user());
        c.setPassword(t.password());
        c.setMaximumPoolSize(3);
        return new HikariDataSource(c);
    }

    private static Variant plain(HikariDataSource pool, int batchSize, Class<?>... types) {
        Map<String, Object> settings = new HashMap<>();
        settings.put("jakarta.persistence.nonJtaDataSource", pool);
        settings.put("hibernate.jdbc.batch_size", batchSize);
        settings.put("hibernate.generate_statistics", "false");
        return Variant.of(settings, types);
    }

    /** 쓰레기를 치운 뒤 살아 있는 메모리예요. 대략의 크기를 비교하는 용도예요. */
    private static long liveMb() {
        for (int i = 0; i < 3; i++) System.gc();
        Runtime r = Runtime.getRuntime();
        return (r.totalMemory() - r.freeMemory()) / 1_000_000;
    }

    private static int managed(EntityManager em) { return em.unwrap(Session.class).getStatistics().getEntityCount(); }

    @Test @DisplayName("영속성 컨텍스트를 비우지 않으면 넣은 만큼 쌓인다")
    void context() {
        Observation log = Observation.start("28-context");
        try (HikariDataSource pool = plainPool(LabDb.isMySql() ? "rewriteBatchedStatements=true" : "reWriteBatchedInserts=true")) {
            for (boolean clear : new boolean[] {false, true}) {
                try (Variant v = plain(pool, 100, Reading.class)) {
                    long before = liveMb();
                    v.run(em -> {
                        // #region flush-clear
                        for (int i = 1; i <= 100_000; i++) {
                            em.persist(new Reading(i));
                            if (clear && i % 1_000 == 0) {
                                em.flush();
                                em.clear();
                            }      // 내보내고, 비워요
                        }
                        // #endregion
                        log.line("10만 건, %s: 커밋 직전 관리 중인 객체 %,d개, 늘어난 메모리 약 %dMB",
                                clear ? "1,000건마다 flush·clear" : "비우지 않음            ", managed(em), Math.max(0, liveMb() - before));
                        em.clear();
                    });
                }
            }
        }
        log.save();
    }

    @Test @DisplayName("컨텍스트가 크면 조회 앞의 자동 flush도 느려진다")
    void dirtyChecking() {
        Observation log = Observation.start("28-dirty-check");
        try (HikariDataSource pool = plainPool(null); Variant v = plain(pool, 100, Reading.class)) {
            v.run(em -> { for (int i = 1; i <= 50_000; i++) { em.persist(new Reading(i)); if (i % 1_000 == 0) { em.flush(); em.clear(); } } });
            for (int size : new int[] {100, 50_000}) {
                v.run(em -> {
                    em.createQuery("select r from Reading r where r.id <= :max", Reading.class).setParameter("max", size).getResultList();
                    long[] ms = new long[20];
                    for (int i = 0; i < 20; i++) {
                        long start = System.nanoTime();
                        em.createQuery("select count(r) from Reading r where r.id = 1", Long.class).getSingleResult();
                        ms[i] = (System.nanoTime() - start) / 1_000;
                    }
                    java.util.Arrays.sort(ms);
                    log.line("관리 중인 객체 %,6d개: 같은 count 쿼리의 중앙값 %.1fms", managed(em), ms[10] / 1000.0);
                });
            }
        }
        log.save();
    }

    @Test @DisplayName("같은 1만 건도 보내는 방법에 따라 걸리는 시간이 다르다")
    void speed() {
        Observation log = Observation.start("28-speed");
        String rewrite = LabDb.isMySql() ? "rewriteBatchedStatements=true" : "reWriteBatchedInserts=true";
        int n = 10_000;
        record Way(String name, String option, int batch, Class<?> type, java.util.function.BiConsumer<Variant, HikariDataSource> work) {}
        java.util.function.BiConsumer<Variant, HikariDataSource> persist = (v, dataSource) -> v.run(em -> { for (int i = 1; i <= n; i++) { em.persist(new Reading(i)); if (i % 1_000 == 0) { em.flush(); em.clear(); } } });
        List<Way> ways = List.of(
                new Way("persist, 배치 없음", null, 0, Reading.class, persist),
                new Way("persist, 배치 100", null, 100, Reading.class, persist),
                new Way("persist, 배치 100, 묶음 옵션 켬", rewrite, 100, Reading.class, persist),
                new Way("IDENTITY, 배치 100, 묶음 옵션 켬", rewrite, 100, IdentityReading.class, (v, dataSource) -> v.run(em -> { for (int i = 1; i <= n; i++) { em.persist(new IdentityReading()); if (i % 1_000 == 0) { em.flush(); em.clear(); } } })),
                new Way("StatelessSession, 배치 100, 묶음 옵션 켬", rewrite, 100, Reading.class, (v, dataSource) -> {
                    // #region stateless
                    // 영속성 컨텍스트가 없어요
                    v.emf.unwrap(SessionFactory.class).inStatelessTransaction(session -> {
                        session.setJdbcBatchSize(100);
                        session.insertMultiple(IntStream.rangeClosed(1, n)
                                .mapToObj(Reading::new).toList());
                    });
                    // #endregion
                }),
                new Way("JdbcTemplate.batchUpdate, 묶음 옵션 켬", rewrite, 100, Reading.class, (v, dataSource) -> {
                    // #region jdbc-batch
                    new TransactionTemplate(new JdbcTransactionManager(dataSource)).executeWithoutResult(status ->
                            new JdbcTemplate(dataSource).batchUpdate("insert into Reading (id, amount, memo) values (?, ?, ?)",
                                    IntStream.rangeClosed(1, n).mapToObj(Reading::new).toList(), 100,
                                    (ps, r) -> { ps.setLong(1, r.id); ps.setInt(2, r.amount); ps.setString(3, r.memo); }));
                    // #endregion
                }));
        for (Way way : ways) {
            try (HikariDataSource pool = plainPool(way.option())) {
                long[] ms = new long[3];
                for (int round = 0; round < 3; round++) {
                    try (Variant v = plain(pool, way.batch(), way.type())) {
                        long start = System.nanoTime();
                        way.work().accept(v, pool);
                        ms[round] = (System.nanoTime() - start) / 1_000_000;
                        assertThat(new JdbcTemplate(pool).queryForObject("select count(*) from " + way.type().getSimpleName(), Integer.class)).isEqualTo(n);
                    }
                }
                java.util.Arrays.sort(ms);
                log.line("%-32s 중앙값 %,6dms (가장 빠름 %,d, 가장 느림 %,d)", way.name(), ms[1], ms[0], ms[2]);
            }
        }
        log.save();
    }

    // --- 나눠서 커밋하고 이어서 하기 -------------------------------------------------------

    // #region progress
    @Entity(name = "OldReading") static class OldReading {
        @Id Long id;
        @Column(length = 400) String memo;
        OldReading() {} OldReading(long id, String memo) {
            this.id = id;
            this.memo = memo;
        }
    }
    @Entity(name = "NewReading") static class NewReading {
        @Id Long id;
        @Column(length = 200) String memo;
        NewReading() {} NewReading(OldReading o) { id = o.id; memo = o.memo; }
    }
    @Entity(name = "CopyProgress") static class CopyProgress {
        @Id String job;
        long lastId;
        CopyProgress() {} CopyProgress(String job) { this.job = job; }
    }

    /** 100건씩 옮기고, 어디까지 했는지를 같은 트랜잭션에 적어요. 옮길 것이 없으면 0이에요. */
    // #region copy-next
    private static int copyNext(EntityManager em) {
        CopyProgress progress = em.find(CopyProgress.class, "copy");
        List<OldReading> rows = em.createQuery("select o from OldReading o "
                + "where o.id > :last order by o.id", OldReading.class)
                .setParameter("last", progress.lastId).setMaxResults(100).getResultList();
        rows.forEach(o -> em.persist(new NewReading(o)));
        if (!rows.isEmpty()) progress.lastId = rows.getLast().id;
        return rows.size();
    }
    // #endregion
    // #endregion

    @Test @DisplayName("일곱 번째 묶음이 실패해도 앞의 600건은 남고, 고친 뒤 601번부터 이어간다")
    void chunks() {
        Observation log = Observation.start("28-chunks");
        try (Variant v = Variant.of(Map.of("hibernate.jdbc.batch_size", 100), OldReading.class, NewReading.class, CopyProgress.class)) {
            v.run(em -> {
                for (int i = 1; i <= 1_000; i++) em.persist(new OldReading(i, i == 650 ? "가".repeat(300) : "기록"));     // 650번이 새 표에는 너무 길어요
                em.persist(new CopyProgress("copy"));
            });
            for (int run = 1; run <= 2; run++) {
                int chunk = 0;
                try {
                    // #region loop
                    // 한 번 부를 때마다 새 트랜잭션, 새 컨텍스트예요
                    while (v.<Integer>call(Ch28BatchTest::copyNext) > 0) chunk++;
                    // #endregion
                    log.line("%d번째 실행: %d묶음 성공", run, chunk);
                } catch (RuntimeException e) { log.line("%d번째 실행: %d묶음 성공 뒤 실패 (%s)", run, chunk, Ch08EntityTest.root(e).replaceAll("(?s)[:\\n].*", "")); }
                log.line("  새 표 %d건, 진행 위치 %d", v.check(Integer.class, "select count(*) from NewReading"), v.check(Long.class, "select lastId from CopyProgress"));
                v.run(em -> em.createQuery("update OldReading o set o.memo = '줄인 기록' where o.id = 650").executeUpdate());     // 원인을 고쳐요
            }
            assertThat(v.check(Integer.class, "select count(*) from NewReading")).isEqualTo(1_000);
        }
        log.save();
    }

    @Test @DisplayName("연습문제 28: 진행 위치를 다른 트랜잭션에 적으면 다시 시작할 때 겹친다")
    void progressApart() {
        Observation log = Observation.start("ex-28");
        try (Variant v = Variant.of(Map.of("hibernate.jdbc.batch_size", 100), OldReading.class, NewReading.class, CopyProgress.class)) {
            v.run(em -> { for (int i = 1; i <= 200; i++) em.persist(new OldReading(i, "기록")); em.persist(new CopyProgress("copy")); });
            // #region ex28
            v.run(em -> em.createQuery("select o from OldReading o where o.id <= 100", OldReading.class)
                    .getResultList().forEach(o -> em.persist(new NewReading(o))));                    // 100건 복사하고 커밋
            // 여기서 서버가 꺼졌어요. 진행 위치를 적는 두 번째 트랜잭션은 실행되지 못했어요
            // #endregion
            log.line("꺼진 뒤: 새 표 %d건, 진행 위치 %d", v.check(Integer.class, "select count(*) from NewReading"), v.check(Long.class, "select lastId from CopyProgress"));
            try { v.<Integer>call(Ch28BatchTest::copyNext); log.line("다시 시작: 성공"); }
            catch (RuntimeException e) { log.line("다시 시작: %s", Ch08EntityTest.root(e).replaceAll("(.{100}).*", "$1…")); }
        }
        log.save();
        assertThat(log.text()).doesNotContain("다시 시작: 성공");
    }

    // --- 많이 읽기 ------------------------------------------------------------------------

    @Test @DisplayName("스트림으로 받아도 드라이버가 전부 미리 읽을 수 있다")
    void reading() {
        Observation log = Observation.start("28-reading");
        int fetch = LabDb.isMySql() ? Integer.MIN_VALUE : 1_000;                      // MySQL은 이 특별한 값이 "한 행씩 흘려보내기"예요
        try (HikariDataSource pool = plainPool(LabDb.isMySql() ? "rewriteBatchedStatements=true" : "reWriteBatchedInserts=true"); Variant v = plain(pool, 1_000, Reading.class)) {
            v.run(em -> { for (int i = 1; i <= 100_000; i++) { em.persist(new Reading(i)); if (i % 1_000 == 0) { em.flush(); em.clear(); } } });
            long base = liveMb();
            v.run(em -> { var list = em.createQuery("select r from Reading r", Reading.class).getResultList(); log.line("getResultList            다 받았을 때 약 %dMB, 관리 중 %,d개", liveMb() - base, managed(em)); assertThat(list).hasSize(100_000); });
            for (boolean stream : new boolean[] {false, true}) {
                v.run(em -> {
                    var query = em.createQuery("select r from Reading r", Reading.class);
                    if (stream) query.setHint("org.hibernate.fetchSize", fetch);
                    try (Stream<Reading> rows = query.getResultStream()) {
                        var it = rows.iterator();
                        it.next();
                        log.line("getResultStream%s 첫 행을 받았을 때 약 %dMB", stream ? " + fetchSize" : "            ", Math.max(0, liveMb() - base));
                    }
                });
            }
            v.run(em -> {
                // #region stream
                long sum = 0;
                int seen = 0;
                try (Stream<Reading> rows = em.createQuery("select r from Reading r",
                        Reading.class)
                        // 다 쓰면 꼭 닫아요
                        .setHint("org.hibernate.fetchSize", fetch).getResultStream()) {
                    for (Reading r : (Iterable<Reading>) rows::iterator) {
                        sum += r.amount;
                        // 읽은 객체도 쌓이니 비워요
                        if (++seen % 1_000 == 0) em.clear();
                    }
                }
                // #endregion
                log.line("끝까지 읽기 %,d건, 합계 %,d, 마지막에 관리 중 %d개", seen, sum, managed(em));
            });
            // #region keyset
            long last = 0, total = 0;
            int queries = 0;
            while (true) {
                long after = last;
                List<Reading> page = v.call(em -> em.createQuery("select r from Reading r where r.id > :after order by r.id", Reading.class)
                        .setParameter("after", after).setMaxResults(1_000).getResultList());      // 1,000건마다 새 트랜잭션이에요
                queries++;
                if (page.isEmpty()) break;
                total += page.size();
                last = page.getLast().id;
            }
            // #endregion
            log.line("키셋으로 읽기 %,d건, 쿼리 %d번", total, queries);
        }
        log.save();
    }

    @Test @DisplayName("흘려보내는 동안 같은 연결로 다른 SQL을 보내면 MySQL은 거절한다")
    void streamingConnection() {
        Observation log = Observation.start("28-streaming-connection");
        int fetch = LabDb.isMySql() ? Integer.MIN_VALUE : 10;
        try (Variant v = Variant.of(Reading.class)) {
            v.run(em -> IntStream.range(0, 100).forEach(i -> em.persist(new Reading(i))));
            try {
                v.run(em -> {
                    try (Stream<Reading> rows = em.createQuery("select r from Reading r", Reading.class).setHint("org.hibernate.fetchSize", fetch).getResultStream()) {
                        rows.limit(1).forEach(r -> em.createQuery("select count(r) from Reading r", Long.class).getSingleResult());
                    }
                });
                log.line("통과");
            } catch (RuntimeException e) { log.line("%s", Ch08EntityTest.root(e).replaceAll("com[.]mysql[.\\w]*@\\w+ ", "")); }
        }
        log.save();
    }
}
