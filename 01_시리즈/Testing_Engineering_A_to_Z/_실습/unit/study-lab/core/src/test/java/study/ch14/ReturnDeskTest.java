package study.ch14;

import org.junit.jupiter.api.Test;
import study.charge.Rental;
import study.desk.ReturnDesk;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static study.RentalBuilder.aRental;

class ReturnDeskTest {
    // #region desk
    final List<String> did = new ArrayList<>();                             // 한 일을 차례로 적어요

    @Test void 정각에_반납하면_200원을_적고_잠근다() {
        Rental rental = aRental().returnedAfterFree(600).build();
        var desk = new ReturnDesk(stoppedAt(rental),
                (id, won) -> did.add("원장 " + won),
                id -> did.add("잠금"));

        assertEquals(200, desk.giveBack(rental));

        assertEquals(List.of("원장 200", "잠금"), did);
    }
    // #endregion

    // #region fail
    @Test void 원장에_적지_못하면_잠그지_않는다() {
        Rental rental = aRental().returnedAfterFree(600).build();
        var desk = new ReturnDesk(stoppedAt(rental),
                (id, won) -> { throw new IllegalStateException("저장 실패"); },
                id -> did.add("잠금"));

        assertThrows(IllegalStateException.class, () -> desk.giveBack(rental));

        assertEquals(List.of(), did);
    }
    // #endregion

    static Clock stoppedAt(Rental rental) { return Clock.fixed(rental.returnedAt(), ZoneOffset.UTC); }
}
