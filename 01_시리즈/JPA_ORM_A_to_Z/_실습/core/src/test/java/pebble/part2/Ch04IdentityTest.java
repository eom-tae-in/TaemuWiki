package pebble.part2;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.station.Station;
import pebble.station.StationId;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 04장. 같은 ID를 두 번 읽었는데 왜 같은 객체일까? */
class Ch04IdentityTest extends LabTest {

    static final StationId A_S1 = new StationId("A", "S1");

    @Test @DisplayName("같은 컨텍스트와 다른 컨텍스트를 세 가지 기준으로 비교한다")
    void sameContextAndNewContext() {
        Observation log = Observation.start("04-identity");
        // #region identity
        Station[] kept = new Station[2];
        tx.executeWithoutResult(status -> {
            kept[0] = em.find(Station.class, A_S1);
            Station again = em.find(Station.class, A_S1);
            log.line("같은 컨텍스트에서 두 번 find:  == %s, SELECT %d번",
                    kept[0] == again, SqlTrace.count("select"));
        });
        SqlTrace.clear();
        tx.executeWithoutResult(status -> kept[1] = em.find(Station.class, A_S1));
        log.line("새 컨텍스트에서 find:          == %s, SELECT %d번",
                kept[0] == kept[1], SqlTrace.count("select"));
        log.line("키가 같은가: %s, 이름이 같은가: %s",
                kept[0].getId().equals(kept[1].getId()),
                kept[0].getNameKo().equals(kept[1].getNameKo()));
        // #endregion
        log.save();
        assertThat(kept[0]).isNotSameAs(kept[1]);
    }

    @Test @DisplayName("JPQL은 SELECT를 보내지만 이미 관리 중인 객체의 값을 바꾸지 않는다")
    void jpqlKeepsManagedInstance() {
        Observation log = Observation.start("04-jpql");
        // #region jpql
        TransactionTemplate readCommitted = new TransactionTemplate(tx.getTransactionManager());
        readCommitted.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);

        readCommitted.executeWithoutResult(status -> {
            Station first = em.find(Station.class, A_S1);
            // 다른 연결에서 바꾸고 커밋까지 해요
            renameFromAnotherTransaction("다른 요청이 바꾼 이름");
            SqlTrace.clear();

            Station fromJpql = em.createQuery("select s from Station s "
                    + "where s.id = :id", Station.class)
                    .setParameter("id", A_S1).getSingleResult();
            String nameOnly = em.createQuery("select s.nameKo from Station s "
                    + "where s.id = :id", String.class)
                    .setParameter("id", A_S1).getSingleResult();

            log.line("SELECT %d번 실행", SqlTrace.count("select"));
            log.line("엔티티로 받기:   같은 객체 %s, 이름 = %s", first == fromJpql,
                    fromJpql.getNameKo());
            log.line("이름만 받기:     %s", nameOnly);
            em.refresh(first);
            log.line("refresh 한 뒤:   %s", first.getNameKo());
        });
        // #endregion
        log.save();
    }

    /** 새 스레드에서 실행해서 지금 트랜잭션과 연결을 공유하지 않게 해요. */
    private void renameFromAnotherTransaction(String name) {
        Thread other = new Thread(() -> SqlTrace.verify(() -> tx.execute(s -> jdbc.update(
                "update station set name_ko = ? where tenant_id = 'A' and station_id = 'S1'", name))));
        other.start();
        try { other.join(10_000); } catch (InterruptedException e) { throw new IllegalStateException(e); }
    }

    @Test @DisplayName("getReference는 값을 읽을 때까지 SELECT를 미룬다")
    void reference() {
        Observation log = Observation.start("04-reference");
        // #region reference
        tx.executeWithoutResult(status -> {
            Station ref = em.getReference(Station.class, A_S1);
            log.line("getReference 직후   SELECT %d번, 진짜 Station 클래스인가 %s, 초기화됐나 %s",
                    SqlTrace.count("select"), ref.getClass() == Station.class,
                    Hibernate.isInitialized(ref));
            ref.getId();
            log.line("getId() 뒤          SELECT %d번", SqlTrace.count("select"));
            ref.getNameKo();
            log.line("getNameKo() 뒤      SELECT %d번, 초기화됐나 %s",
                    SqlTrace.count("select"), Hibernate.isInitialized(ref));
            log.line("이어서 find         같은 객체인가 %s",
                    ref == em.find(Station.class, A_S1));
        });
        tx.executeWithoutResult(status -> {
            Station ghost = em.getReference(Station.class, new StationId("A", "없음"));
            log.line("없는 키도 참조는 만들어진다: %s", ghost.getId());
            assertThatThrownBy(ghost::getNameKo)
                    .isInstanceOf(EntityNotFoundException.class)
                    .satisfies(e -> log.line("값을 읽는 순간 %s",
                            e.getClass().getSimpleName()));
        });
        // #endregion
        log.save();
    }

    @Test @DisplayName("엔티티의 네 가지 상태와 contains")
    void lifecycle() {
        Observation log = Observation.start("04-states");
        // #region states
        // 상태를 천천히 보려고 직접 만들어요
        try (EntityManager own = emf.createEntityManager()) {
            own.getTransaction().begin();
            Station s = new Station(new StationId("A", "S9"), "새 대여소");
            show(log, own, s, "new로 만든 직후 (비영속)");
            own.persist(s);
            show(log, own, s, "persist 직후 (관리)");
            own.flush();
            show(log, own, s, "flush 직후 (관리)");
            own.detach(s);
            show(log, own, s, "detach 직후 (준영속)");
            Station managed = own.merge(s);
            show(log, own, managed, "merge가 돌려준 객체 (관리)");
            own.remove(managed);
            show(log, own, managed, "remove 직후 (삭제)");
            own.getTransaction().commit();
            show(log, own, managed, "커밋 뒤");
        }
        // #endregion
        log.save();
    }

    private void show(Observation log, EntityManager own, Station s, String when) {
        String sql = SqlTrace.events().stream().filter(SqlTrace.Event::isSql).map(e -> e.kind.toUpperCase())
                .reduce((a, b) -> a + " " + b).orElse("없음");
        log.line("%s: contains=%s, 그 사이 SQL: %s", when, own.contains(s), sql);
        SqlTrace.clear();
    }
}
