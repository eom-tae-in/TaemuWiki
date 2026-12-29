package pebble.part6;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.function.Function;

import jakarta.persistence.EntityGraph;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.payment.PayState;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.rental.RideState;
import org.hibernate.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.EntityGraph.EntityGraphType;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;

/** 22장. 쿼리 한 번이 언제 더 비쌀까? (실습 C5) */
class Ch22FetchTest extends LabTest {

    static final String WHERE = """
            where r.id.tenantId = :tenant and r.rideState = :closed
              and r.startedUtc >= :fromUtc and r.startedUtc < :untilUtc
            order by r.startedUtc desc, r.id.rentalId desc""";

    // #region dto
    public record PaidRow(String rentalId, String stationName, long capturedKrw) {}
    // #endregion

    // #region repo
    interface Rentals extends Repository<Rental, RentalId> {
        @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"station", "attempts"})
        List<Rental> findByIdTenantIdAndRideStateOrderByIdRentalId(String tenantId,
                RideState state);
    }
    // #endregion

    private <T> TypedQuery<T> bind(TypedQuery<T> q) {
        return q.setParameter("tenant", "A").setParameter("closed", RideState.CLOSED)
                .setParameter("fromUtc", Ch21CountTest.FROM).setParameter("untilUtc", Ch21CountTest.UNTIL);
    }

    @Test @DisplayName("C5: 같은 화면을 여덟 가지로 만든다")
    void eightWays() {
        Observation log = Observation.start("22-ways");
        measure(log, "하나씩 지연 로딩        ", em -> bind(em.createQuery("select r from Rental r " + WHERE, Rental.class)).getResultList());
        // #region ways
        // #region ways-join
        measure(log, "fetch join 둘           ", em -> bind(em.createQuery(
                "select r from Rental r join fetch r.station left "
                        + "join fetch r.attempts " + WHERE, Rental.class))
                        .getResultList());
        // #endregion
        // #region ways-graph
        measure(log, "EntityGraph             ", em -> {
            EntityGraph<Rental> graph = em.createEntityGraph(Rental.class);
            graph.addAttributeNodes("station", "attempts");
            return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
                    .setHint("jakarta.persistence.fetchgraph", graph).getResultList();
        });
        // #endregion
        measure(log, "배치 로딩(10)           ", em -> {
            em.unwrap(Session.class).setFetchBatchSize(10);
            return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
                    .getResultList();
        });
        measure(log, "서브셀렉트              ", em -> {
            em.unwrap(Session.class).setSubselectFetchingEnabled(true);
            return bind(em.createQuery("select r from Rental r " + WHERE, Rental.class))
                    .getResultList();
        });
        // #region ways-balance
        measure(log, "대여소만 fetch join+배치", em -> {
            em.unwrap(Session.class).setFetchBatchSize(10);
            return bind(em.createQuery("select r from Rental r join fetch r.station "
                    + WHERE, Rental.class)).getResultList();
        });
        // #endregion
        // #endregion
        tx.executeWithoutResult(status -> {
            SqlTrace.clear();
            // #region paid
            List<PaidRow> rows = bind(em.createQuery("""
                    select new pebble.part6.Ch22FetchTest$PaidRow(r.id.rentalId, s.nameKo,
                        coalesce((select sum(p.amountKrw) from PaymentAttempt p
                        where p.rental = r and p.payState = CAPTURED), 0L))
                    from Rental r join r.station s
                    """ + WHERE, PaidRow.class)).getResultList();
            // #endregion
            log.line("전용 DTO(성공액만)       %s", shape(0, rows.size()));
            assertThat(rows).extracting(PaidRow::capturedKrw).containsExactly(0L, 200L, 1000L, 1000L);
        });
        log.save();
    }

    private void measure(Observation log, String name, Function<EntityManager, List<Rental>> read) {
        tx.executeWithoutResult(status -> {
            SqlTrace.clear();
            List<Rental> rentals = read.apply(em);
            int children = 0;
            for (Rental r : rentals) { r.getStation().getNameKo(); children += r.getAttempts().size(); }
            log.line("%s %s", name, shape(children, rentals.size()));
            assertThat(rentals).extracting(r -> r.getId().getRentalId()).containsExactly("R05", "R04", "R03", "R02");
            assertThat(children).isEqualTo(5);
        });
    }

    /** 쿼리 수, 읽은 행, 읽은 칸(행 × 열), 결과로 받은 객체 수를 한 줄로 적어요. */
    private static String shape(int children, int results) {
        long cells = 0;
        for (SqlTrace.Event e : SqlTrace.events()) {
            if (e.kind.equals("select")) cells += e.rows * columns(e.sql);
        }
        Tally t = Tally.now();
        return "쿼리 %d번, 행 %2d, 칸 %2d, 결과 %d건, 결제 객체 %d개".formatted(t.total(), t.rows(), cells, results, children);
    }

    static int columns(String sql) {
        int depth = 0, columns = 1;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '(') depth++;
            else if (c == ')') depth--;
            else if (c == ',' && depth == 0) columns++;
            else if (depth == 0 && sql.regionMatches(true, i, " from ", 0, 6)) return columns;
        }
        return columns;
    }

    @Test @DisplayName("SQL은 여섯 행, 돌려받은 대여는 네 건: 중복은 Hibernate가 접었다")
    void rowsAndRoots() {
        Observation log = Observation.start("22-rows");
        tx.executeWithoutResult(status -> {
            List<Rental> rentals = bind(em.createQuery("select r from Rental r join fetch r.station left join fetch r.attempts " + WHERE, Rental.class)).getResultList();
            log.line("fetch join: 돌려받은 대여 %d건", rentals.size()).sql().line("");
            SqlTrace.clear();
            List<Rental> joined = bind(em.createQuery("select r from Rental r left join r.attempts p " + WHERE, Rental.class)).getResultList();
            log.line("fetch 없는 join: 돌려받은 대여 %d건 %s", joined.size(), joined.stream().map(r -> r.getId().getRentalId()).toList()).sql();
        });
        log.save();
    }

    @Test @DisplayName("fetch join을 안쪽 조인으로 쓰면 결제가 없는 대여가 사라진다")
    void innerLosesParent() {
        Observation log = Observation.start("22-inner");
        tx.executeWithoutResult(status -> {
            for (String join : List.of("left join fetch r.attempts", "join fetch r.attempts")) {
                List<Rental> rentals = bind(em.createQuery("select r from Rental r " + join + " " + WHERE, Rental.class)).getResultList();
                log.line("%-26s %s", join, rentals.stream().map(r -> r.getId().getRentalId()).toList());
                em.clear();
            }
        });
        log.save();
    }

    @Test @DisplayName("fetch join에 조건을 걸면 일부만 든 컬렉션이 만들어진다")
    void partialCollection() {
        Observation log = Observation.start("22-partial");
        tx.executeWithoutResult(status -> {
            // #region partial
            Rental partial = em.createQuery("""
                    select r from Rental r left join fetch r.attempts p
                    where r.id = :id and p.payState = CAPTURED""", Rental.class)
                    .setParameter("id", new RentalId("A", "R02")).getSingleResult();
            log.line("결제 시도 %d건 (DB에는 %d건)", partial.getAttempts().size(),
                    SqlTrace.verify(() ->
                            jdbc.queryForObject("select count(*) from payment_attempt "
                                    + "where tenant_id='A' and rental_id='R02'",
                                    Integer.class)));
            // 같은 트랜잭션의 다른 코드
            Rental again = em.find(Rental.class, new RentalId("A", "R02"));
            log.line("다른 코드가 본 결제 시도 %d건, 실패한 시도 %d건",
                    again.getAttempts().size(),
                    again.getAttempts().stream()
                    .filter(p -> p.getPayState() == PayState.FAILED).count());
            // #endregion
        });
        log.sql().save();
    }

    @Test @DisplayName("Spring Data의 @EntityGraph")
    void springData() {
        Observation log = Observation.start("22-spring");
        tx.executeWithoutResult(status -> {
            var rentals = new JpaRepositoryFactory(em).getRepository(Rentals.class).findByIdTenantIdAndRideStateOrderByIdRentalId("A", RideState.CLOSED);
            rentals.forEach(r -> { r.getStation().getNameKo(); r.getAttempts().size(); });
            log.line("대여 %d건", rentals.size()).sql();
        });
        assertThat(EntityGraphType.FETCH.getKey()).isEqualTo("jakarta.persistence.fetchgraph");
        log.save();
    }
}
