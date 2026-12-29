package pebble.variants;

import java.util.List;
import java.util.Map;

import pebble.lab.Observation;
import pebble.lab.SqlTrace;
import pebble.lab.Variant;
import pebble.variants.Ch22CollectionsTest.SetCharge;
import pebble.variants.Ch22CollectionsTest.SetPhoto;
import pebble.variants.Ch22CollectionsTest.SetRide;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 23장. 메모리에서 자르는 일을 아예 막는 설정. */
class Ch23FetchLimitTest {

    @Test @DisplayName("fail_on_pagination_over_collection_fetch를 켜면 메모리에서 자르기 전에 실패한다")
    void failFast() {
        Observation log = Observation.start("23-fail-fast");
        // #region fail-fast
        var settings = Map.of("hibernate.query.fail_on_pagination_over_collection_fetch", "true");
        // #endregion
        try (Variant v = Variant.of(settings, SetRide.class, SetCharge.class, SetPhoto.class)) {
            v.run(em -> {
                for (long i = 1; i <= 3; i++) {
                    SetRide ride = new SetRide(i);
                    em.persist(ride);
                    em.persist(new SetCharge(i * 10, ride));
                    em.persist(new SetCharge(i * 10 + 1, ride));
                }
            });
            for (String order : List.of("r.id desc", "c.id desc")) {
                SqlTrace.clear();
                try {
                    List<String> found = v.call(em -> em.createQuery("select r from SetRide r join fetch r.charges c order by " + order, SetRide.class)
                            .setMaxResults(2).getResultList().stream().map(r -> r.id + "번(결제 " + r.charges.size() + "건)").toList());
                    log.line("order by %s: %s", order, found).line(SqlTrace.events().stream().filter(e -> e.kind.equals("select")).findFirst().orElseThrow().toString());
                } catch (RuntimeException e) { log.line("order by %s: 실패 %s", order, Ch08EntityTest.root(e)); }
            }
        }
        log.save();
    }
}
