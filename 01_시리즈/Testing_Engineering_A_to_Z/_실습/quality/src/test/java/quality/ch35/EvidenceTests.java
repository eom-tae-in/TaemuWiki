package quality.ch35;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(Evidence.class) @TestMethodOrder(MethodOrderer.Random.class)
class EvidenceTests {
    static final List<String> LEDGER = Collections.synchronizedList(new ArrayList<>());

    // #region late
    @Test void 끝나지_않은_일을_남긴다() {
        Thread.ofPlatform().name("보상-일꾼").start(() -> {     // 기다리지 않고 끝나요
            sleep(30); LEDGER.add("늦은 보상"); sleep(100);
        });
    }
    @Test void 장부가_비어_있다() {
        LEDGER.clear();
        sleep(60);
        assertEquals(List.of(), LEDGER);
    }
    // #endregion
    static void sleep(int ms) { try { Thread.sleep(ms); } catch (InterruptedException e) { throw new IllegalStateException(e); } }
}
