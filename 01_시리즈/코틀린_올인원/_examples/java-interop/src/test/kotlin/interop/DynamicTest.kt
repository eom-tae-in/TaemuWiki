package interop

import interop.compiled.Alarm
import interop.compiled.Card
import interop.compiled.Cash
import interop.compiled.OPEN_HOUR
import interop.compiled.Points
import interop.compiled.label
import interop.compiled.labelWithGuard
import interop.compiled.later
import interop.compiled.menuBoard
import interop.compiled.receipt
import interop.compiled.startLog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DynamicTest {
    @Test
    fun sameAnswersEitherWay() {
        assertEquals(listOf("카드", "포인트", "현금"), listOf(Card("1"), Points(0), Cash).map(::label))
        assertEquals(listOf("카드", "빈 포인트", "포인트", "현금"), listOf(Card("1"), Points(0), Points(3), Cash).map(::labelWithGuard))
        assertEquals("라떼 4500원", receipt("라떼", 4_500))
    }

    @Test
    fun samObjectHasNoClassFile() {
        val task = later("라떼")
        assertTrue(task.javaClass.isHidden)
    }

    @Test
    fun touchingOnePropertyPreparesTheWholeFile() {
        assertEquals("딩동 9", "${Alarm.SOUND} $OPEN_HOUR")
        assertEquals("메뉴판", menuBoard)
        assertEquals("메뉴판 재고표 ", startLog.toString())
        assertEquals(5, Alarm.volume)
        assertEquals("메뉴판 재고표 알림 ", startLog.toString())
    }
}
