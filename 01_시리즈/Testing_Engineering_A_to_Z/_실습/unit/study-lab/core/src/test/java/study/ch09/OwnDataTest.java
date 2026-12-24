package study.ch09;

import org.junit.jupiter.api.Test;
import study.charge.Rental;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static study.RentalBuilder.aRental;

/** 저장소는 함께 써도, 각자 만든 대여만 보면 순서와 병렬에 흔들리지 않아요. */
class OwnDataTest {
    static final Map<String, Integer> SHARED = new ConcurrentHashMap<>();   // 함께 쓰는 DB를 흉내 냈어요

    // #region own
    @Test void 정각에_반납하면_한_구간만_적는다() {
        Rental rental = aRental().returnedAfterFree(600).build();

        charge(rental);

        assertEquals(200, SHARED.get(rental.id()));             // 전체 건수가 아니라 내 대여만 봐요
    }
    // #endregion

    @Test void 일_초_늦으면_두_구간을_적는다() {
        Rental rental = aRental().returnedAfterFree(601).build();
        charge(rental);
        assertEquals(400, SHARED.get(rental.id()));
    }

    static void charge(Rental r) {
        long over = java.time.Duration.between(r.freeUntil(), r.returnedAt()).toSeconds();
        SHARED.merge(r.id(), (int) study.FeePolicy.price(over), Integer::sum);
    }
}
