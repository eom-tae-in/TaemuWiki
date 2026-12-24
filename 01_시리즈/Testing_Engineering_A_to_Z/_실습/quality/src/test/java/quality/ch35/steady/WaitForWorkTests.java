package quality.ch35.steady;

import org.junit.jupiter.api.*;

import java.time.Duration;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** 시작한 일은 시작한 테스트가 끝을 봐요. 장부도 테스트마다 새것이에요. */
@TestMethodOrder(MethodOrderer.Random.class)
class WaitForWorkTests {
    final List<String> ledger = Collections.synchronizedList(new ArrayList<>());

    // #region join
    @Test void 시작한_일이_끝난_것을_본다() throws Exception {
        var worker = Thread.ofPlatform().start(() -> {
            sleep(30); ledger.add("보상");
        });
        assertTrue(worker.join(Duration.ofSeconds(5)), "일꾼이 안 끝남");
        assertEquals(List.of("보상"), ledger);
    }
    // #endregion
    @Test void 장부가_비어_있다() { sleep(60); assertEquals(List.of(), ledger); }

    static void sleep(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}
