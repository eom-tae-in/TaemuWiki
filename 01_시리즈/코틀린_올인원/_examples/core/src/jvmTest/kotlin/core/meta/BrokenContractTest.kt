package core.meta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BrokenContractTest {
    @Test
    fun compilerBelievesTheLie() {
        assertEquals(2, broken("바다"))
        assertFailsWith<NullPointerException> { broken(null) }
    }
}
