package cafe

import kotlin.reflect.full.IllegalCallableAccessException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class Recipe(val name: String, private val cost: Int)

class ReflectionTest {
    @Test
    fun sameAnswerAsGenerated() {
        val coffee = Coffee("라떼", memo = null)
        assertEquals(coffee.toMap(), toMapByReflection(coffee))
    }

    // region private
    @Test
    fun privateValueFailsWhileRunning() {
        val failure = assertFailsWith<IllegalCallableAccessException> { toMapByReflection(Recipe("라떼", 1200)) }
        assertContains(failure.message!!, "private")
    }
    // endregion
}
