package interop

import interop.jvm.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JvmBasicsTest {
    @Test
    fun objectIsPreparedOnFirstUse() =
        assertEquals(listOf("앱 시작", "아직 사전을 안 썼어요", "사전 준비", "단어 3개"), openApp())

    @Test
    fun framesPileUp() = assertEquals(listOf("pay", "checkout"), checkout())

    @Test
    fun tooManyFrames() {
        assertEquals(1_000, countDown(1_000))
        assertFailsWith<StackOverflowError> { countDown(10_000_000) }
    }

    @Test
    fun digitSum() = assertEquals(4_500, digitSum(1_000))
}
