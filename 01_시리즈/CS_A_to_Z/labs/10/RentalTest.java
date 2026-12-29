import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import org.junit.jupiter.api.*;

class RentalTest {
    final Map<String, String> members = Map.of("U1", "A", "U2", "A");
    final Rental rental = new Rental(members, () -> {});

    // region t1
    @Test @DisplayName("T1 가능한 자전거를 승인하면 201이고 그 자전거만 HELD가 된다")
    void t1() {
        // 준비: A/B17, A/B18, B/B17이 모두 AVAILABLE (Rental의 생성자)
        // 실행
        var r = rental.approve("A", "U1", "k1", "B17");
        // 확인
        assertEquals(201, r.status());
        assertEquals("HELD", rental.state("A/B17"));
        assertEquals("AVAILABLE", rental.state("A/B18"));
        assertEquals("AVAILABLE", rental.state("B/B17"));
        assertEquals(1, rental.approvals());
    }
    // endregion

    @Test @DisplayName("T2 응답을 잃고 같은 요청을 다시 보내면 같은 승인 번호를 받는다")
    void t2() {
        var first = rental.approve("A", "U1", "k1", "B17");
        var again = rental.approve("A", "U1", "k1", "B17");
        assertEquals(first, again);
        assertEquals(1, rental.approvals());
    }

    @Test @DisplayName("T4 같은 키로 다른 자전거를 요청하면 KEY_REUSED")
    void t4() {
        rental.approve("A", "U1", "k1", "B17");
        assertEquals("KEY_REUSED", rental.approve("A", "U1", "k1", "B18").code());
        assertEquals("AVAILABLE", rental.state("A/B18"));
    }

    @Test @DisplayName("T5 다른 지역의 자전거는 403이고 아무것도 안 바뀐다")
    void t5() {
        assertEquals(403, rental.approve("B", "U1", "k1", "B17").status());
        assertEquals("AVAILABLE", rental.state("B/B17"));
    }

    // region t6
    @Test @DisplayName("T6 자전거를 바꾼 뒤 고장 나면 되돌아가고, 다시 하면 승인은 1건")
    void t6() {
        var broken = new boolean[]{true};
        var r = new Rental(members, () -> { if (broken[0]) throw new IllegalStateException("고장"); });
        assertThrows(IllegalStateException.class, () -> r.approve("A", "U1", "k1", "B17"));
        assertEquals("AVAILABLE", r.state("A/B17"));
        broken[0] = false;
        assertEquals(201, r.approve("A", "U1", "k1", "B17").status());
        assertEquals(1, r.approvals());
    }
    // endregion
}
