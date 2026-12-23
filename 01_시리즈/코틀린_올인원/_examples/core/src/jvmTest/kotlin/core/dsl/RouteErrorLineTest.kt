package core.dsl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RouteErrorLineTest {
    @Test
    fun earlyCheckPointsAtTheWrongLine() {
        val here = Throwable().stackTrace.first().lineNumber
        val failure = assertFailsWith<IllegalArgumentException> {
            routes {
                get("/health") { "ok" }
                get("health") { "ok" }
            }
        }
        val line = failure.stackTrace.first { it.fileName == "RouteErrorLineTest.kt" }.lineNumber
        assertEquals(here + 4, line)
    }
}
