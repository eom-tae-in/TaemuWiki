package pebble.part7;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import pebble.LabTest;
import pebble.lab.JdbcSpy;
import pebble.lab.LabDb;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

/** 25장. 메서드가 둘이면 트랜잭션도 두 개일까? */
class Ch25PropagationTest extends LabTest {

    @Autowired PlatformTransactionManager manager;

    private TransactionTemplate with(int propagation) { return with(manager, propagation, TransactionDefinition.ISOLATION_DEFAULT); }

    private static TransactionTemplate with(PlatformTransactionManager manager, int propagation, int isolation) {
        TransactionTemplate t = new TransactionTemplate(manager);
        t.setPropagationBehavior(propagation);
        t.setIsolationLevel(isolation);
        return t;
    }

    private void rename(String id, String name) { em.find(Station.class, new StationId("A", id)).rename(name); }

    @Test @DisplayName("REQUIRED는 같은 트랜잭션에 올라타고, REQUIRES_NEW는 연결을 하나 더 쓴다")
    void requiredAndNew() {
        Observation log = Observation.start("25-required-new");
        for (int inner : List.of(TransactionDefinition.PROPAGATION_REQUIRED, TransactionDefinition.PROPAGATION_REQUIRES_NEW)) {
            SqlTrace.clear();
            try {
                // #region nested-calls
                tx.executeWithoutResult(outer -> {
                    rename("S1", "바깥이 바꾼 이름");
                    // 안쪽 메서드라고 생각하세요
                    with(inner).executeWithoutResult(status -> {
                        rename("S2", "안쪽이 바꾼 이름");
                        em.flush();
                    });
                    throw new IllegalStateException("바깥에서 실패");
                });
                // #endregion
            } catch (IllegalStateException e) { /* 결과를 보려고 잡아요 */ }
            log.line(inner == TransactionDefinition.PROPAGATION_REQUIRED ? "REQUIRED" : "REQUIRES_NEW")
               .line("S1 %s / S2 %s", committedName("A", "S1"), committedName("A", "S2")).sql(true).line("");
            SqlTrace.verify(() -> jdbc.update("update station set name_ko = '도서관' where tenant_id = 'A' and station_id = 'S2'"));
        }
        log.save();
    }

    @Test @DisplayName("JPA 트랜잭션 관리자는 NESTED를 기본으로 거절한다")
    void nestedJpa() {
        Observation log = Observation.start("25-nested");
        tx.executeWithoutResult(outer -> {
            try { with(TransactionDefinition.PROPAGATION_NESTED).executeWithoutResult(status -> {}); log.line("JPA: 통과"); }
            catch (RuntimeException e) { log.line("JpaTransactionManager: %s", e.getClass().getSimpleName()).line("  %s", e.getMessage()); }
        });
        // JDBC만 쓰는 관리자에서는 저장점으로 동작해요
        try (HikariDataSource pool = pool(1)) {
            var spied = JdbcSpy.wrap(pool);
            JdbcTemplate plain = new JdbcTemplate(spied);
            var jdbcManager = new JdbcTransactionManager(spied);
            SqlTrace.clear();
            // #region savepoint
            with(jdbcManager, TransactionDefinition.PROPAGATION_REQUIRED, -1)
                    .executeWithoutResult(outer -> {
                plain.update("update station set name_ko = '바깥' where tenant_id = 'A' "
                        + "and station_id = 'S1'");
                try {
                    with(jdbcManager, TransactionDefinition.PROPAGATION_NESTED, -1)
                            .executeWithoutResult(status -> {
                        plain.update("update station set name_ko = '안쪽' "
                                + "where tenant_id = 'A' and station_id = 'S2'");
                        throw new IllegalStateException("안쪽만 실패");
                    });
                } catch (IllegalStateException e) { /* 안쪽만 되돌리고 계속해요 */ }
            });
            // #endregion
            log.line("").line("JdbcTransactionManager의 NESTED").sql();
        }
        log.line("S1 %s / S2 %s", committedName("A", "S1"), committedName("A", "S2")).save();
        assertThat(committedName("A", "S1")).isEqualTo("바깥");
        assertThat(committedName("A", "S2")).isEqualTo("도서관");
    }

    private static HikariDataSource pool(int size) {
        LabDb.Target t = LabDb.target("pebble_core");
        HikariConfig c = new HikariConfig();
        c.setJdbcUrl(t.url());
        c.setUsername(t.user());
        c.setPassword(t.password());
        c.setMaximumPoolSize(size);
        c.setMinimumIdle(size);
        c.setConnectionTimeout(1000);
        return new HikariDataSource(c);
    }

    @Test @DisplayName("연결이 하나뿐인 풀에서 REQUIRES_NEW는 자기 자신을 기다리다 실패한다")
    void poolExhaustion() {
        Observation log = Observation.start("25-pool");
        for (int size : new int[] {1, 2}) {
            try (HikariDataSource pool = pool(size)) {
                var m = new JdbcTransactionManager(pool);
                JdbcTemplate plain = new JdbcTemplate(pool);
                long start = System.nanoTime();
                String result;
                try {
                    with(m, TransactionDefinition.PROPAGATION_REQUIRED, -1).executeWithoutResult(outer -> {
                        plain.queryForObject("select 1", Integer.class);
                        with(m, TransactionDefinition.PROPAGATION_REQUIRES_NEW, -1).executeWithoutResult(inner -> plain.queryForObject("select 1", Integer.class));
                    });
                    result = "성공";
                } catch (RuntimeException e) { result = e.getClass().getSimpleName(); }
                log.line("풀 크기 %d: %s%s", size, result, (System.nanoTime() - start) / 1_000_000 >= 900 ? " (연결을 1초 기다리다 포기)" : "");
            }
        }
        log.save();
    }

    @Test @DisplayName("격리 수준에 따라 같은 트랜잭션의 두 번째 조회가 달라진다")
    void isolation() {
        Observation log = Observation.start("25-isolation");
        for (int level : new int[] {TransactionDefinition.ISOLATION_READ_COMMITTED, TransactionDefinition.ISOLATION_REPEATABLE_READ}) {
            SqlTrace.verify(() -> jdbc.update("update station set name_ko = '가람역' where tenant_id = 'A' and station_id = 'S1'"));
            with(manager, TransactionDefinition.PROPAGATION_REQUIRED, level).executeWithoutResult(status -> {
                // #region isolation
                String name = "select s.nameKo from Station s where s.id.tenantId = 'A' "
                        + "and s.id.stationId = 'S1'";
                Station station = em.find(Station.class, new StationId("A", "S1"));
                String first = em.createQuery(name, String.class).getSingleResult();
                // 다른 연결이 커밋했어요
                elsewhere(() ->
                        jdbc.update("update station set name_ko = '중앙역' "
                                + "where tenant_id = 'A' and station_id = 'S1'"));
                // SQL이 다시 나가요
                String second = em.createQuery(name, String.class).getSingleResult();
                // SQL이 안 나가요
                String cached = em.find(Station.class, new StationId("A", "S1"))
                        .getNameKo();
                // #endregion
                log.line("%-15s 첫 조회 %s, 두 번째 조회 %s, find로 받은 객체 %s", level == TransactionDefinition.ISOLATION_READ_COMMITTED ? "READ COMMITTED" : "REPEATABLE READ", first, second, cached);
                assertThat(station.getNameKo()).isEqualTo(cached);
            });
        }
        log.save();
    }

    /** 다른 스레드의 다른 연결에서 실행하고 끝나기를 기다려요. */
    private static void elsewhere(Runnable work) {
        try { CompletableFuture.runAsync(work).get(5, TimeUnit.SECONDS); } catch (Exception e) { throw new IllegalStateException(e); }
    }

    @Test @DisplayName("새 스레드에는 트랜잭션도 세션도 따라가지 않는다")
    void otherThread() {
        Observation log = Observation.start("25-thread");
        tx.executeWithoutResult(status -> {
            // #region thread
            pebble.rental.Rental rental = em.find(pebble.rental.Rental.class,
                    new pebble.rental.RentalId("A", "R02"));
            boolean here = TransactionSynchronizationManager.isActualTransactionActive();
            boolean there = CompletableFuture.supplyAsync(TransactionSynchronizationManager::isActualTransactionActive).join();
            // #endregion
            log.line("부른 스레드의 트랜잭션 %s, 새 스레드의 트랜잭션 %s", here, there);
            String write = CompletableFuture.supplyAsync(() -> {
                try { em.persist(new Station(new StationId("A", "S9"), "새 대여소")); return "성공"; }
                catch (RuntimeException e) { return e.getClass().getSimpleName() + ": " + e.getMessage(); }
            }).join();
            log.line("새 스레드에서 persist  %s", write);
            assertThat(rental).isNotNull();
        });
        log.save();
    }

    @Test @DisplayName("외부 API를 트랜잭션 안에서 기다리면 연결도 함께 기다린다")
    void externalCall() throws Exception {
        Observation log = Observation.start("25-external");
        for (boolean inside : new boolean[] {true, false}) {
            try (HikariDataSource pool = pool(2)) {
                pool.setConnectionTimeout(5000);
                var brief = with(new JdbcTransactionManager(pool), TransactionDefinition.PROPAGATION_REQUIRED, -1);
                JdbcTemplate plain = new JdbcTemplate(pool);
                CountDownLatch go = new CountDownLatch(1), done = new CountDownLatch(8);
                for (int i = 0; i < 8; i++) {
                    Thread.startVirtualThread(() -> {
                        try {
                            go.await();
                            // #region external
                            if (inside) {
                                brief.executeWithoutResult(s -> {
                                    plain.queryForObject("select 1", Integer.class);
                                    payGateway();
                                });   // 연결을 쥔 채 기다려요
                            } else {
                                brief.executeWithoutResult(s ->
                                        plain.queryForObject("select 1", Integer.class));
                                payGateway();   // 연결을 돌려준 뒤 기다려요
                            }
                            // #endregion
                        } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
                        finally { done.countDown(); }
                    });
                }
                long start = System.nanoTime();
                go.countDown();
                assertThat(done.await(20, TimeUnit.SECONDS)).isTrue();
                long ms = (System.nanoTime() - start) / 1_000_000;
                log.line("외부 API(300ms)를 트랜잭션 %s에서: 요청 8개, 연결 2개, 전체 약 %.1f초", inside ? "안" : "밖", Math.round(ms / 100.0) / 10.0);
            }
        }
        log.save();
    }

    private static void payGateway() {
        try { Thread.sleep(300); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    @Test @DisplayName("커밋된 뒤에만 실행하는 일")
    void afterCommit() {
        Observation log = Observation.start("25-after-commit");
        Runnable sendText = () -> log.line("문자 발송 (이 순간 DB의 이름 %s)", committedElsewhere());
        for (boolean fail : new boolean[] {false, true}) {
            try {
                tx.executeWithoutResult(status -> {
                    // #region after-commit
                    rename("S1", "중앙역");
                    var afterCommit = new TransactionSynchronization() {
                        @Override public void afterCommit() {
                            sendText.run();   // 문자를 보내요
                        }
                    };
                    TransactionSynchronizationManager.registerSynchronization(afterCommit);
                    // #endregion
                    if (fail) throw new IllegalStateException();
                });
            } catch (IllegalStateException e) { log.line("롤백: 문자를 보내지 않았어요"); }
        }
        log.save();
    }

    private String committedElsewhere() {
        String[] name = new String[1];
        elsewhere(() -> name[0] = committedName("A", "S1"));
        return name[0];
    }
}
