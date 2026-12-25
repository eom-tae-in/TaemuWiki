package kinds;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import ride.rental.RentalReturned;
import ride.rewards.application.RewardBook;
import ride.rewards.domain.ReturnPolicy.Quote;

/** 장부라면 누가 만들었든 지켜야 하는 것. 가짜와 진짜가 모두 이 시험을 받아요. */
public abstract class BookRules {
    protected abstract RewardBook book();
    static RentalReturned fact(String tenant, String event) { return new RentalReturned(tenant, event, "R1", "U1", "B17", Instant.EPOCH); }
    //#region rules
    @Test
    void oneRentalIsPaidOnlyOnce() {
        var book = book();
        book.grant(fact("A", "E1"), new Quote("v1", 200));
        assertThrows(DuplicateKeyException.class,
                () -> book.grant(fact("A", "E2"), new Quote("v1", 200)));
    }
    @Test
    void anotherRegionIsAnotherRental() {
        var book = book();
        book.grant(fact("A", "E1"), new Quote("v1", 200));
        assertTrue(book.paid("A", "R1").isPresent());
        assertTrue(book.paid("B", "R1").isEmpty());
    }
    //#endregion
    @Test
    void theSameNewsIsRememberedOnce() {
        var book = book(); book.remember(fact("A", "E1"));
        assertThrows(DuplicateKeyException.class, () -> book.remember(fact("A", "E1")));
        assertTrue(book.seen("B", "E1").isEmpty());
    }
}
