package quality.ch35;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuarantineTests {
    // #region use
    @Quarantine(owner = "보상 팀 이안", until = "2026-01-31",
            evidence = "시드 7에서 실패")
    @Test void 보상이_한_번만_나간다() { fail("아직 안 고쳤어요"); }
    // #endregion

    @Test void 옆의_테스트는_계속_돈다() { assertTrue(true); }
}
