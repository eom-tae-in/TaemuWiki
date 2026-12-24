package draft

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AgoUtilTest {
    @AfterTest
    fun restoreGlobalSetting() {
        AgoUtil.justNow = 60
    }

    // region swapped
    @Test
    fun swappedBooleansStillCompile() {
        assertEquals("3분 전", AgoUtil.text(180, true, false))
        assertEquals("방금 전", AgoUtil.text(180, false, true)) // 바뀌었다
    }
    // endregion

    @Test
    fun oneScreenChangesAnother() {
        AgoUtil.justNow = 600 // 다른 화면이 바꿨다
        assertEquals("방금 전", AgoUtil.text(180, true, false))
    }

    @Test
    fun acceptsTimeThatHasNotComeYet() {
        assertEquals("방금 전", AgoUtil.text(-180, true, false))
        assertEquals("-3일 전", AgoUtil.dayText(false, -3))
    }
}
