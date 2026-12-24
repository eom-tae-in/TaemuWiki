package study.ch10;

import org.junit.jupiter.api.Test;
import study.charge.Rental;
import study.refund.RefundRejected;

import java.time.*;

import static org.junit.jupiter.api.Assertions.*;

/** 받은 600원보다 많은 800원을 돌려달라는 요청이에요. */
class WideCatchTests {
    static Rental rental(String id) { return new Rental(id, "U1", Instant.EPOCH, Duration.ofMinutes(60), null); }

    // #region wide
    @Test void 예외_종류를_넓게_잡아요() {
        Rental forgotten = null;                                       // 준비를 빠뜨렸어요
        assertThrows(RuntimeException.class,
                () -> RefundUnderTest.accept(forgotten, 600, 800));
    }

    @Test void 준비하다_난_예외로_통과해요() {
        assertThrows(IllegalArgumentException.class, () -> {
            Rental rental = rental(" ");                               // 여기서 이미 터져요
            RefundUnderTest.accept(rental, 600, 800);
        });
    }
    // #endregion

    // #region narrow
    @Test void 받은_돈보다_많이_요청하면_거절한다() {
        Rental rental = rental("R1");                                  // 준비는 람다 밖에서

        RefundRejected e = assertThrows(RefundRejected.class,
                () -> RefundUnderTest.accept(rental, 600, 800));       // 한 번만 불러요

        assertEquals("OVER_CHARGED", e.code);                          // 이유까지 확인해요
        assertEquals("R1", e.rentalId);
    }
    // #endregion
}
