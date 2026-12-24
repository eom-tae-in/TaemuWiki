package quality.ch35.steady;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.ServerSocket;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** 여섯 테스트에서 흔들리는 까닭을 없앴어요. */
class ASteadyTests {
    // #region state
    final List<String> ledger = new ArrayList<>();      // 테스트마다 새 장부

    @Test void 가_장부에_한_건을_적는다() { ledger.add("R1"); assertEquals(1, ledger.size()); }
    @Test void 나_장부는_비어서_시작한다() { assertEquals(List.of(), ledger); }
    // #endregion

    // #region time
    @Test void 다_자정을_넘기면_다음_날이다() {
        var now = LocalDateTime.of(2026, 3, 10, 23, 30);    // 시각을 테스트가 정해요
        assertEquals(LocalDate.of(2026, 3, 11), now.plusHours(1).toLocalDate());
    }
    // #endregion

    // #region seed
    @ParameterizedTest @ValueSource(ints = {700, 701})      // 찾은 홀수를 고정해요
    void 라_나누고_남은_1원을_더한다(int won) {
        assertEquals(won, won / 2 + (won - won / 2));
    }
    // #endregion

    // #region slow
    @Test void 마_끝날_때까지_기다린다() throws Exception {
        var done = new CompletableFuture<String>();
        Thread.ofPlatform().start(() -> { work(); done.complete("끝"); });
        assertEquals("끝", done.get(20, TimeUnit.SECONDS));  // 제한은 고장 났을 때만 써요
    }
    // #endregion
    static void work() { double x = 1; for (int i = 0; i < 400_000; i++) x = Math.sin(x) + 1; if (x < 0) throw new AssertionError(); }

    // #region port
    @Test void 바_빈_포트를_받는다() throws Exception {
        try (var server = new ServerSocket(0)) { Thread.sleep(50); assertTrue(server.getLocalPort() > 0); }
    }
    // #endregion
}
