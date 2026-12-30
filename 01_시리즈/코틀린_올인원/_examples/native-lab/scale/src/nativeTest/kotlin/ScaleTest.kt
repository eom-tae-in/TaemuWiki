import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScaleTest {
    @Test
    fun missingSlotIsNull() = assertNull(weigh(slot = 9))

    @Test
    fun readsTheStruct() = assertEquals(250, weigh(slot = 1)?.grams)

    @Test
    fun readsTheString() = assertEquals("저울 A-2", scaleName())

    @Test
    fun emptyArrayNeverReachesC() = assertEquals(0, totalGrams(intArrayOf()))

    @Test
    fun listenerGetsEveryValue() = assertEquals(listOf(18, 19, 20), watch(times = 3))

    @Test
    fun readsTheEnvironment() = assertTrue(home().startsWith("/"))
}
