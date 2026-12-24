package race

import kotlin.test.Test
import kotlin.test.assertEquals

/** 빠르기는 달라도 답은 어디서나 같아야 한다 */
class WorkTest {
    @Test
    fun answersAreTheSame() {
        assertEquals(1_542_256_704, intWork())
        assertEquals(8_603_312_673_916_688_000, longWork())
        assertEquals(20 * 131_071, treeWork())
        assertEquals(500_001, textWork())
        assertEquals(66_673, listWork())
    }
}
