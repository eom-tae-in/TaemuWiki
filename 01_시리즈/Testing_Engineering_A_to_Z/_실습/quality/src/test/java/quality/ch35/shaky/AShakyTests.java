package quality.ch35.shaky;

import org.junit.jupiter.api.*;

import java.net.ServerSocket;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/** 가끔 실패하는 테스트 여섯 개. 까닭이 모두 달라요. */
class AShakyTests {
    static final Clock CLOCK = System.getProperty("now") == null ? Clock.fixed(Instant.parse("2026-03-10T10:00:00Z"), ZoneOffset.UTC)
            : Clock.fixed(Instant.parse(System.getProperty("now")), ZoneOffset.UTC);
    static final Random RANDOM = new Random(Long.getLong("seed", 2));
    // #region state
    static final List<String> LEDGER = Collections.synchronizedList(new ArrayList<>());

    @Test void 가_장부에_한_건을_적는다() {
        LEDGER.add("R1");
        assertFalse(LEDGER.isEmpty());
    }
    @Test void 나_장부를_비우고_시작한다() {
        if (LEDGER.contains("R1")) LEDGER.clear();      // 앞 테스트가 먼저 돌았다고 믿어요
        else fail("R1이 없음. 앞 테스트가 아직 안 돌았어요");
    }
    // #endregion

    // #region time
    @Test void 다_한_시간_뒤도_오늘이다() {
        var now = LocalDateTime.now(CLOCK);
        assertEquals(now.toLocalDate(), now.plusHours(1).toLocalDate());
    }
    // #endregion

    // #region seed
    @Test void 라_둘로_나눠도_합이_같다() {
        int won = RANDOM.nextInt(1, 10) * 100 + (RANDOM.nextInt(4) == 0 ? 1 : 0);   // 가끔 홀수
        assertEquals(won, won / 2 + won / 2);
    }
    // #endregion

    // #region slow
    @Test void 마_30ms_안에_끝난다() throws Exception {
        var done = new CompletableFuture<String>();
        Thread.ofPlatform().start(() -> { work(); done.complete("끝"); });
        assertDoesNotThrow(() -> done.get(30, TimeUnit.MILLISECONDS));
    }
    // #endregion
    static void work() { double x = 1; for (int i = 0; i < 400_000; i++) x = Math.sin(x) + 1; if (x < 0) throw new AssertionError(); }

    // #region port
    @Test void 바_정해진_포트를_연다() throws Exception {
        try (var server = new ServerSocket(18_099)) { Thread.sleep(50); assertTrue(server.isBound()); }
    }
    // #endregion
}
