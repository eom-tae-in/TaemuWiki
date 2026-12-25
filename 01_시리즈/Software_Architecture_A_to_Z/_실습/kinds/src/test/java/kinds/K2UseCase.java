package kinds;

import static org.junit.jupiter.api.Assertions.*;
import static ride.rewards.Credits.Result.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import ride.rental.RentalReturned;
import ride.rewards.application.PostReward;
import ride.rewards.domain.ReturnPolicy;

/** 유스케이스와 가짜 장부. 일의 차례와 어떤 값을 넘기는지를 맡아요. */
class K2UseCase {
    static final Instant MARCH = Instant.parse("2026-03-31T14:59:59.999Z");
    static RentalReturned fact(String event) { return new RentalReturned("A", event, "R1", "U1", "B17", MARCH); }
    //#region usecase
    @Test
    void lateNewsIsPaidByTheReturnTime() {
        var book = new MemoryBook();
        var post = new PostReward(book, new ReturnPolicy());
        assertEquals(POSTED, post.post(fact("E1")));
        assertEquals(SEEN_EVENT, post.post(fact("E1")));
        assertEquals(ALREADY_PAID, post.post(fact("E2")));
        assertEquals(200, book.points.get("A/U1"));    // 3월에 반납했어요
    }
    //#endregion
}
