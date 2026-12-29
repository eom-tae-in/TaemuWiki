import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.*;

class SoldOutTest {
    @Test @DisplayName("이미 확보된 자전거를 다른 사람이 요청하면 BIKE_UNAVAILABLE이고 승인은 그대로 1건")
    void soldOut() {
        var rental = new Rental(Map.of("U1", "A", "U2", "A"), () -> {});
        rental.approve("A", "U1", "k1", "B17");
        assertEquals("BIKE_UNAVAILABLE", rental.approve("A", "U2", "k2", "B17").code());
        assertEquals(1, rental.approvals());
    }

    @Test @DisplayName("두 사람이 우연히 같은 키를 써도 서로 다른 요청이다")
    void sameKeyDifferentUser() {
        var rental = new Rental(Map.of("U1", "A", "U2", "A"), () -> {});
        assertEquals("R1", rental.approve("A", "U1", "k1", "B17").approvalId());
        assertEquals("R2", rental.approve("A", "U2", "k1", "B18").approvalId());
    }
}
