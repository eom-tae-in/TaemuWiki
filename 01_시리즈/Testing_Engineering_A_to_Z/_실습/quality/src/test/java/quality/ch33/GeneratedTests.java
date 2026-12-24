package quality.ch33;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeneratedTests {
    // #region generated
    @Test void 금액만_읽는다() {
        assertEquals(200, new Handmade("R1", 200).won());
        assertEquals(200, new AsRecord("R1", 200).won());
        assertEquals(200, new AsData("R1", 200).getWon());
    }
    // #endregion
}
