package study.answers;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;

/** 연습문제 10. 잔액 1,000점에서 1,500점을 쓰려고 해요. -Drule=off면 잔액 검사가 없는 구현이에요. */
class PointTests {
    static class NotEnough extends RuntimeException {
        final int balance;
        NotEnough(int balance) { super("잔액이 부족해요: " + balance); this.balance = balance; }
    }
    static int use(Integer balance, int points) {
        int now = balance;                                   // null이면 여기서 터져요
        if (!"off".equals(System.getProperty("rule")) && points > now) throw new NotEnough(now);
        return now - points;
    }

    @Test void a() { assertThrows(Exception.class, () -> use(null, 1500)); }
    @Test void b() {
        try { use(1000, 1500); }
        catch (NotEnough e) { assertEquals(1000, e.balance); }
    }
    @Test void c() { assertThrows(NotEnough.class, () -> use(1000, 1500)); }
    @Test void d() { assertThat(List.of("사용", "사용")).containsOnly("사용"); }      // 이력이 한 건이어야 해요
    @Test void fixedB() {
        NotEnough e = assertThrows(NotEnough.class, () -> use(1000, 1500));
        assertEquals(1000, e.balance);
    }
}
