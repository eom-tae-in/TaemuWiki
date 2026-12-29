package pebble.part6;

import static pebble.rental.search.RentalSpecs.inState;
import static pebble.rental.search.RentalSpecs.inTenant;
import static pebble.rental.search.RentalSpecs.startedIn;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.rental.RentalRepository;
import pebble.rental.RideState;
import pebble.rental.search.RentalFilter.Period;
import pebble.rental.search.RentalPages;
import pebble.rental.search.RentalPages.Cursor;
import org.hibernate.Session;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.support.JpaRepositoryFactory;
import org.springframework.data.repository.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/** 23장. 결제 내역까지 읽으면서 대여 두 건씩 정확히 나누려면? */
class Ch23PageTest extends LabTest {

    // #region repo
    interface Rentals extends Repository<Rental, RentalId> {
        String WHERE = " where r.id.tenantId = ?1 and r.rideState = CLOSED "
                + "and r.startedUtc >= ?2 and r.startedUtc < ?3";

        @Query("select r from Rental r" + WHERE)
        // 전체 수까지
        // #region repo-page
        Page<Rental> page(String tenantId, Instant from, Instant until,
                Pageable pageable);
        // #endregion

        @Query("select r from Rental r" + WHERE)
        // 다음이 있는지만
        // #region repo-slice
        Slice<Rental> slice(String tenantId, Instant from, Instant until,
                Pageable pageable);
        // #endregion

        @Query("select r from Rental r join fetch r.station" + WHERE)
        Page<Rental> pageWithStation(String tenantId, Instant from, Instant until,
                Pageable pageable);

        Window<Rental> findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
                String tenantId, RideState state, Instant from, Instant until,
                ScrollPosition position, Sort sort);
    }
    // #endregion

    // #region order
    static final Sort NEWEST = Sort.by(Sort.Order.desc("startedUtc"),
            Sort.Order.desc("id.rentalId"));
    // #endregion

    static final Period DAY = new Period(Ch21CountTest.FROM, Ch21CountTest.UNTIL);      // 한국 날짜 5월 18일

    @Autowired RentalPages pages;
    @Autowired RentalRepository rentals;
    @Autowired PlatformTransactionManager transactions;

    private Rentals repo() { return new JpaRepositoryFactory(em).getRepository(Rentals.class); }
    static List<String> ids(Iterable<Rental> rentals) { List<String> all = new ArrayList<>(); rentals.forEach(r -> all.add(r.getId().getRentalId())); return all; }

    @Test @DisplayName("Page는 전체 수를, Slice는 다음이 있는지만 안다")
    void pageAndSlice() {
        Observation log = Observation.start("23-page-slice");
        tx.executeWithoutResult(status -> {
            // #region page
            Page<Rental> page = repo().page("A", DAY.from(), DAY.until(), PageRequest.of(0, 2, NEWEST));
            log.line("Page  %s, 전체 %d건, %d쪽 중 1쪽, 다음 있음 %s", ids(page), page.getTotalElements(), page.getTotalPages(), page.hasNext());
            // #endregion
            log.sql().line("");
            // #region slice
            Slice<Rental> slice = repo().slice("A", DAY.from(), DAY.until(), PageRequest.of(0, 2, NEWEST));
            log.line("Slice %s, 다음 있음 %s", ids(slice), slice.hasNext());
            // #endregion
            log.sql().line("");
            Page<Rental> all = repo().page("A", DAY.from(), DAY.until(), PageRequest.of(0, 10, NEWEST));
            log.line("Page(크기 10) 전체 %d건, SELECT %d번", all.getTotalElements(), SqlTrace.count("select"));
        });
        log.save();
    }

    @Test @DisplayName("fetch join이 있는 @Query에서 Spring Data가 만든 count 쿼리")
    void derivedCount() {
        Observation log = Observation.start("23-count");
        tx.executeWithoutResult(status -> {
            repo().pageWithStation("A", DAY.from(), DAY.until(), PageRequest.of(0, 2, NEWEST));
            log.sql();
        });
        log.save();
    }

    @Test @DisplayName("시각만 커서로 쓰면 같은 시각의 대여를 잃는다")
    void keyset() {
        Observation log = Observation.start("23-keyset");
        SqlTrace.clear();
        // #region walk
        Cursor cursor = null;
        int no = 1;
        do {
            var slab = pages.closedAfter("A", DAY, cursor, 2);
            log.line("%d쪽 %s, 다음 커서 %s", no++, ids(slab.rentals()), slab.next());
            cursor = slab.next();
        } while (cursor != null);
        // #endregion
        log.line("").line("2쪽을 읽은 SQL");
        SqlTrace.Event second = SqlTrace.events().stream().filter(e -> e.kind.equals("select")).toList().get(1);
        log.line(second.toString());
        tx.executeWithoutResult(status -> {
            // #region time-only
            List<Rental> next = em.createQuery("""
                    select r from Rental r
                    where r.id.tenantId = 'A' and r.rideState = CLOSED and r.startedUtc >= :from and r.startedUtc < :last
                    order by r.startedUtc desc, r.id.rentalId desc""", Rental.class)
                    .setParameter("from", DAY.from()).setParameter("last", Instant.parse("2026-05-18T00:00:00Z"))            // R04의 시각
                    .setMaxResults(2).getResultList();
            // #endregion
            log.line("").line("R04 다음을 시각만으로 찾으면 %s", ids(next));
            assertThat(ids(next)).doesNotContain("R03");
        });
        log.save();
    }

    @Test @DisplayName("괄호를 빠뜨리면 지역 조건이 풀린다")
    void parenthesis() {
        Observation log = Observation.start("23-parenthesis");
        SqlTrace.verify(() -> jdbc.update("""
                insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
                values ('B', 'R01', 'S1', 'U9', '2026-05-18 00:00:00', 'CLOSED', 3000)"""));
        tx.executeWithoutResult(status -> {
            // #region parenthesis
            // #region parenthesis-two
            String wrong = "r.id.tenantId = 'A' "
                    + "and r.startedUtc < :t or r.startedUtc = :t "
                            + "and r.id.rentalId < :id";
            String right = "r.id.tenantId = 'A' "
                    + "and (r.startedUtc < :t or r.startedUtc = :t "
                            + "and r.id.rentalId < :id)";
            // #endregion
            // Hibernate 확장 문법
            String tuple = "r.id.tenantId = 'A' "
                    + "and (r.startedUtc, r.id.rentalId) < (:t, :id)";
            // #endregion
            for (String where : List.of(wrong, right, tuple)) {
                List<Rental> next = em.createQuery("select r from Rental r where " + where + " order by r.startedUtc desc, r.id.rentalId desc", Rental.class)
                        .setParameter("t", Instant.parse("2026-05-18T00:00:00Z")).setParameter("id", "R04").getResultList();
                log.line("%s %s", where.equals(wrong) ? "괄호 없음" : where.equals(right) ? "괄호 있음" : "튜플 비교", next.stream().map(r -> r.getId().toString()).toList());
            }
            log.line("").line("튜플 비교의 SQL").line(SqlTrace.events().getLast().toString());
        });
        log.save();
    }

    @Test @DisplayName("1쪽을 본 뒤 새 대여가 들어오면 offset은 겹치고 커서는 겹치지 않는다")
    void shifting() {
        Observation log = Observation.start("23-shift");
        var first = pages.closedAfter("A", DAY, null, 2);
        log.line("1쪽                   %s", ids(first.rentals()));
        SqlTrace.verify(() -> jdbc.update("""
                insert into rental (tenant_id, rental_id, station_id, rider_id, started_utc, ride_state, fee_krw)
                values ('A', 'R09', 'S1', 'U1', '2026-05-18 14:59:59', 'CLOSED', 500)"""));
        log.line("새 대여 R09가 맨 앞에 들어왔어요");
        tx.executeWithoutResult(status -> log.line("offset 2로 읽은 2쪽   %s", ids(repo().slice("A", DAY.from(), DAY.until(), PageRequest.of(1, 2, NEWEST)))));
        log.line("커서로 읽은 2쪽       %s", ids(pages.closedAfter("A", DAY, first.next(), 2).rentals()));
        log.save();
    }

    @Test @DisplayName("Spring Data의 Window와 키셋 스크롤")
    void window() {
        Observation log = Observation.start("23-window");
        tx.executeWithoutResult(status -> {
            // #region window
            ScrollPosition position = ScrollPosition.keyset();   // 맨 앞부터
            Window<Rental> window;
            do {
                window = repo().findFirst2ByIdTenantIdAndRideStateAndStartedUtcGreaterThanEqualAndStartedUtcLessThan(
                        "A", RideState.CLOSED, DAY.from(), DAY.until(), position, NEWEST);
                log.line("%s 다음 있음 %s", ids(window), window.hasNext());
                // 마지막 대여의 정렬 값
                if (window.hasNext()) position = window.positionAt(window.size() - 1);
            } while (window.hasNext());
            // #endregion
            log.line("커서에 든 값 %s", position).line("").line("2쪽을 읽은 SQL")
               .line(SqlTrace.events().stream().filter(e -> e.kind.equals("select")).toList().get(1).toString()).line("");
        });
        // #region window-spec
        Specification<Rental> closed = inTenant("A").and(inState(RideState.CLOSED)).and(startedIn(DAY));
        ScrollPosition afterR04 = ScrollPosition.forward(java.util.Map.of("startedUtc", Instant.parse("2026-05-18T00:00:00Z"),
                "id.rentalId", "R04", "id", new RentalId("A", "R04")));
        // #endregion
        log.line("같은 일을 Specification으로 하면: %s", Ch20LazyTest.attempt(() -> tx.execute(status ->
                ids(rentals.findBy(closed, q -> q.sortBy(NEWEST).limit(2).scroll(afterR04))))).replaceAll(" \\(pebble.*", ""));
        log.save();
    }

    @Test @DisplayName("컬렉션 fetch join과 setMaxResults를 함께 쓰면 무슨 SQL이 나갈까")
    void collectionFetchWithLimit() {
        Observation log = Observation.start("23-fetch-limit");
        // #region fetch-limit
        String fetch = """
                select r from Rental r left join fetch r.attempts
                where r.id.tenantId = :tenant and r.startedUtc >= :from
                and r.startedUtc < :until and r.rideState = CLOSED
                """;
        page(log, "대여의 열로 정렬 ", fetch + "order by r.startedUtc desc, r.id desc");
        page(log, "키의 일부로 정렬 ",
                fetch + "order by r.startedUtc desc, r.id.rentalId desc");
        page(log, "자식의 열로 정렬 ", """
                select r from Rental r left join fetch r.attempts p
                where r.id.tenantId = :tenant and r.startedUtc >= :from
                and r.startedUtc < :until and r.rideState = CLOSED
                order by p.amountKrw desc, r.id desc""");
        // #endregion
        log.save();
    }

    private void page(Observation log, String name, String jpql) {
        SqlTrace.clear();
        List<String> warnings = warnings(() -> tx.executeWithoutResult(status -> {
            // #region fetch-limit-run
            List<Rental> rentals = em.createQuery(jpql, Rental.class).setParameter("tenant", "A")
                    .setParameter("from", DAY.from()).setParameter("until", DAY.until())
                    .setMaxResults(2).getResultList();
            // #endregion
            log.line("%s 대여 %s, 결제 시도 수 %s", name, ids(rentals), rentals.stream().map(r -> r.getAttempts().size()).toList());
        }));
        log.line("경고: %s", warnings.isEmpty() ? "없음" : warnings.getFirst())
           .line(firstSelect()).line("");
    }

    private static String firstSelect() { return SqlTrace.events().stream().filter(e -> e.kind.equals("select")).findFirst().orElseThrow().toString(); }

    private static List<String> warnings(Runnable work) {
        Logger logger = (Logger) LoggerFactory.getLogger("org.hibernate.orm.query");
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try { work.run(); } finally { logger.detachAppender(appender); }
        return appender.list.stream().map(e -> e.getLevel() + " " + e.getFormattedMessage()).toList();
    }

    @Test @DisplayName("번호를 먼저 나누고 상세를 읽는다")
    void idsFirst() {
        Observation log = Observation.start("23-ids-first");
        SqlTrace.clear();
        List<Rental> first = pages.closedWithAttempts("A", DAY, 0, 2);                       // 트랜잭션이 끝난 뒤에도 다 읽혀 있어요
        String sql = SqlTrace.dump();
        List<Rental> second = pages.closedWithAttempts("A", DAY, 2, 2);
        for (List<Rental> page : List.of(first, second)) {
            page.forEach(r -> log.line("%s쪽 %s %s 결제 시도 %d건", page == first ? "1" : "2", r.getId().getRentalId(), r.getStation().getNameKo(), r.getAttempts().size()));
        }
        log.line("").line("1쪽의 SQL").line(sql);
        SqlTrace.clear();
        log.line("끝을 넘긴 페이지 %s, SELECT %d번", pages.closedWithAttempts("A", DAY, 100, 2), SqlTrace.count("select"));
        assertThat(ids(first)).containsExactly("R05", "R04");
        assertThat(ids(second)).containsExactly("R03", "R02");
        log.save();
    }

    @Test @DisplayName("컬렉션은 배치에 맡기면 번호를 따로 읽지 않아도 된다")
    void batchInstead() {
        Observation log = Observation.start("23-batch");
        tx.executeWithoutResult(status -> {
            // #region batch
            // 설정 파일이라면 hibernate.default_batch_fetch_size
            em.unwrap(Session.class).setFetchBatchSize(4);
            List<Rental> rentals = em.createQuery("""
                    select r from Rental r join fetch r.station
                    where r.id.tenantId = 'A' and r.rideState = CLOSED
                    and r.startedUtc >= :from and r.startedUtc < :until
                    order by r.startedUtc desc, r.id.rentalId desc""",
                            // 대여 하나에 대여소는 하나라 행이 늘지 않아요
                            Rental.class)
                    .setParameter("from", DAY.from()).setParameter("until", DAY.until())
                    .setMaxResults(2).getResultList();
            rentals.forEach(r -> log.line("%s %s 결제 시도 %d건",
                    r.getId().getRentalId(),
                            r.getStation().getNameKo(), r.getAttempts().size()));
            // #endregion
        });
        log.sql().save();
    }

    @Test @DisplayName("번호를 읽고 상세를 읽는 사이에 대여가 바뀌면")
    void between() {
        Observation log = Observation.start("23-between");
        TransactionTemplate other = new TransactionTemplate(transactions);
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        tx.executeWithoutResult(status -> {
            List<String> ids = em.createQuery("select r.id.rentalId from Rental r where r.id.tenantId = 'A' and r.rideState = CLOSED and r.startedUtc < :until order by r.startedUtc desc, r.id.rentalId desc", String.class)
                    .setParameter("until", DAY.until())
                    .setMaxResults(2).getResultList();
            log.line("먼저 읽은 번호      %s", ids);
            other.executeWithoutResult(s -> {                             // 다른 사람이 R05를 지우고 커밋했어요
                jdbc.update("delete from rental where tenant_id = 'A' and rental_id = 'R05'");
            });
            List<Rental> details = em.createQuery("select r from Rental r where r.id.tenantId = 'A' and r.id.rentalId in :ids", Rental.class)
                    .setParameter("ids", ids).getResultList();
            log.line("상세로 읽은 대여    %d건", details.size());
        });
        String isolation = SqlTrace.verify(() -> tx.execute(s -> isolation()));
        log.line("격리 수준           %s", isolation).save();
    }

    private String isolation() {
        return jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<String>) c -> switch (c.getTransactionIsolation()) {
            case java.sql.Connection.TRANSACTION_REPEATABLE_READ -> "REPEATABLE READ";
            case java.sql.Connection.TRANSACTION_READ_COMMITTED -> "READ COMMITTED";
            default -> "기타";
        });
    }
}
