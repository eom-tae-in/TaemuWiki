package pebble.part8;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;

import jakarta.persistence.EntityManager;
import pebble.LabTest;
import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.payment.PayState;
import pebble.payment.PaymentAttempt;
import pebble.rental.Rental;
import pebble.rental.RentalId;
import pebble.rental.RentalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 29장. 엔티티를 API 응답에 그대로 넣으면 어떻게 될까? OSIV를 끈 앱과 켠 앱에서 똑같이 실행해요. */
@AutoConfigureMockMvc
@Import({OsivScenarios.Screens.class, OsivScenarios.RentalScreen.class})
abstract class OsivScenarios extends LabTest {

    static int eventsAtServiceEnd;
    static long serviceMicros;

    // #region card
    /** 화면에 필요한 것만 담은 응답이에요. 엔티티를 밖으로 내보내지 않아요. */
    record RentalCard(String rentalId, String stationName, Instant startedUtc,
            Integer feeKrw, long paidKrw) {
        static RentalCard of(Rental r) {
            long paid = r.getAttempts().stream()
                    .filter(a -> a.getPayState() == PayState.CAPTURED)
                    .mapToLong(PaymentAttempt::getAmountKrw).sum();
            return new RentalCard(r.getId().getRentalId(), r.getStation().getNameKo(),
                    r.getStartedUtc(), r.getFeeKrw(), paid);
        }
    }
    // #endregion

    @TestConfiguration(proxyBeanMethods = false)
    static class Screens {
        private final RentalRepository rentals;
        private final EntityManager em;
        Screens(RentalRepository rentals, EntityManager em) { this.rentals = rentals; this.em = em; }

        // #region services
        @Transactional(readOnly = true)
        public List<Rental> recentEntities() {   // 엔티티를 그대로 돌려줘요
            return rentals.findTop2ByIdTenantIdOrderByStartedUtcDescIdRentalIdDesc("A");
        }

        @Transactional(readOnly = true)
        public List<RentalCard> recentCards() {   // 트랜잭션 안에서 응답을 다 만들어요
            return recentEntities().stream().map(RentalCard::of).toList();
        }

        @Transactional(readOnly = true)
        // 결제가 한 건 있는 대여예요
        public Rental withPayments() {
            return em.find(Rental.class, new RentalId("A", "R03"));
        }
        // #endregion
    }

    // #region controller
    @RestController static class RentalScreen {
        private final Screens service;
        RentalScreen(Screens service) { this.service = service; }

        @GetMapping("/lab/entity")
        // 엔티티를 바로 JSON으로
        List<Rental> entity() {
            return measured(service::recentEntities);
        }

        @GetMapping("/lab/entity-with-payments")
        Rental entityWithPayments() { return measured(service::withPayments); }

        @GetMapping("/lab/convert-late")
        List<RentalCard> convertLate() {
            return measured(service::recentEntities).stream().map(RentalCard::of)
                    .toList();
        }   // 컨트롤러에서 변환

        @GetMapping("/lab/convert-inside")
        // 서비스에서 변환
        List<RentalCard> convertInside() {
            return measured(service::recentCards);
        }
    }
    // #endregion

    /** 서비스가 끝난 순간까지의 SQL 기록 길이와 시간을 적어 둬요. */
    private static <T> T measured(java.util.function.Supplier<T> service) {
        long start = System.nanoTime();
        T result = service.get();
        serviceMicros = (System.nanoTime() - start) / 1_000;
        eventsAtServiceEnd = SqlTrace.events().size();
        return result;
    }

    @Autowired MockMvcTester mvc;
    @Value("${spring.jpa.open-in-view}") boolean osiv;

    private String get(String path) {
        try {
            var result = mvc.get().uri(path).exchange();
            if (result.getUnresolvedException() != null) return root(result.getUnresolvedException());
            if (result.getMvcResult().getResolvedException() != null) return result.getResponse().getStatus() + " " + root(result.getMvcResult().getResolvedException());
            String body = new String(result.getResponse().getContentAsByteArray(), java.nio.charset.StandardCharsets.UTF_8);
            return result.getResponse().getStatus() + " " + (body.length() > 400 ? body.substring(0, 400) + "… (" + body.length() + "글자)" : body);
        } catch (Exception e) { return root(e); }
    }

    static String root(Throwable e) {
        while (e.getCause() != null && e.getCause() != e) e = e.getCause();
        String message = String.valueOf(e.getMessage()).lines().findFirst().orElse("");
        return e.getClass().getSimpleName() + ": " + (message.length() > 220 ? message.substring(0, 220) + "…" : message);
    }

    @Test @DisplayName("응답을 만드는 자리에 따라 SQL이 서비스 밖에서도 나간다")
    void timeline() {
        for (String path : List.of("convert-late", "convert-inside")) {
            Observation log = Observation.start("29-" + (osiv ? "osiv" : "closed") + "-" + path);
            String answer = get("/lab/" + path);
            log.line("%s", answer).line("");
            var events = SqlTrace.events();
            for (int i = 0; i < events.size(); i++) {
                if (i == eventsAtServiceEnd) log.line("---- 서비스 끝 ----");
                var e = events.get(i);
                log.line("%s", e.sql == null ? "[" + e.kind + "]" : e.sql.replaceAll("^select .*? from (\\w+) .*", "select … from $1") + " → " + e.rows + "행");
            }
            if (eventsAtServiceEnd >= events.size()) log.line("---- 서비스 끝 ----");
            log.save();
        }
    }

    @Test @DisplayName("엔티티를 그대로 내보내면 서로를 가리키는 연관이 끝없이 이어진다")
    void entityAsJson() {
        Observation log = Observation.start("29-" + (osiv ? "osiv" : "closed") + "-entity");
        log.line("대여 두 건을 그대로\n%s", get("/lab/entity")).line("SELECT %d번\n", SqlTrace.count("select"));
        SqlTrace.clear();
        log.line("결제가 있는 대여를 그대로\n%s", get("/lab/entity-with-payments")).save();
    }

    @Test @DisplayName("서비스 구간과 전체 HTTP 구간을 따로 잰다")
    void measure() {
        if (!osiv) return;
        Observation log = Observation.start("29-measure");
        for (String path : List.of("convert-late", "convert-inside")) {
            long[] service = new long[200], total = new long[200];
            for (int i = -100; i < 200; i++) {                                 // 앞의 100번은 준비 실행이라 버려요
                SqlTrace.clear();
                long start = System.nanoTime();
                get("/lab/" + path);
                if (i < 0) continue;
                total[i] = (System.nanoTime() - start) / 1_000;
                service[i] = serviceMicros;
            }
            Arrays.sort(service);
            Arrays.sort(total);
            long inService = SqlTrace.events().subList(0, eventsAtServiceEnd).stream().filter(e -> e.kind.equals("select")).count();
            log.line("%-15s 서비스 SELECT %d번 %.1fms / 전체 HTTP SELECT %d번 %.1fms (200번의 중앙값)", path, inService, service[100] / 1000.0, SqlTrace.count("select"), total[100] / 1000.0);
            SqlTrace.clear();
        }
        log.save();
        assertThat(log.text()).contains("convert-inside");
    }
}
