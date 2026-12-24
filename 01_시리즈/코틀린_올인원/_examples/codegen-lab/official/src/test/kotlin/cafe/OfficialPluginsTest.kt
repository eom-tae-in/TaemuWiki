package cafe

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OfficialPluginsTest {
    // region open-test
    @Test
    fun allOpenRemovesFinal() {
        assertFalse(Modifier.isFinal(OrderService::class.java.modifiers))
        assertFalse(Modifier.isFinal(OrderService::class.java.getMethod("accept", String::class.java).modifiers))
        assertTrue(Modifier.isFinal(Receipt::class.java.modifiers))
    }
    // endregion

    // region noarg-test
    @Test
    fun noArgSkipsEverything() {
        val guest = Guest::class.java.getDeclaredConstructor().newInstance()
        assertEquals<String?>(null, guest.name)
        assertEquals(0, guest.visits)
        assertEquals<String?>(null, guest.label)
    }
    // endregion

    @Test
    fun lambdaGetsReceiver() = assertEquals("라떼 4500\n모카 5000", StringBuilder().also(menuBoard::write).toString())

    @Test
    fun kotlinSeesLombokAccessors() =
        assertEquals("7번 라떼", describe(Ticket().apply { menu = "라떼"; number = 7 }))

    @Test
    fun plainClassHasNoSuchConstructor() {
        assertFailsWith<NoSuchMethodException> { Receipt::class.java.getDeclaredConstructor() }
    }

    // region power
    @Test
    fun powerAssertShowsTheMiddle() {
        val prices = listOf(4500, 5000)
        val paid = 10000
        val failure = assertFailsWith<AssertionError> { assertTrue(prices.sum() == paid) }
        assertEquals(MIDDLE_VALUES, failure.message!!.trim())
    }
    // endregion
}

private val MIDDLE_VALUES = """
assertTrue(prices.sum() == paid)
           |      |     |  |
           |      9500  |  10000
           [4500, 5000] false
""".trim()
