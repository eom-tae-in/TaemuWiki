package bike.ride;

import bike.approval.BikeHeld;
import bike.ride.Lock.Told;
import broken.ride.Defects;
import org.junit.jupiter.api.*;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** 자물쇠와 말하는 순서. 장치와 장부는 대역이에요. */
class UnlockDeskTests {
    final Lock lock = mock();
    final RideBook book = mock();
    final BikeHeld held = new BikeHeld("A", "A1", "B17");

    @BeforeEach void command() { when(book.commandFor("A", "A1")).thenReturn("D1"); }

    // #region unlock
    @Test void 답이_없으면_또_열지_않고_같은_번호로_묻는다() {
        when(lock.open("D1", "B17")).thenReturn(Told.UNKNOWN);
        when(lock.ask("D1")).thenReturn(new Told(9L));

        Defects.desk(lock, book).open(held);

        verify(lock, times(1)).open("D1", "B17");
        verify(book).started("A", "D1", 9L);
    }
    @Test void 끝내_모르면_대여를_시작하지_않는다() {
        when(lock.open("D1", "B17")).thenReturn(Told.UNKNOWN);
        when(lock.ask("D1")).thenReturn(Told.UNKNOWN);

        Defects.desk(lock, book).open(held);

        verify(book, never()).started(any(), any(), anyLong());
    }
    // #endregion
}
