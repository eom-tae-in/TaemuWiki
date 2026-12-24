package core.foundations

import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class PageTest {
    // region node
    @Test
    fun nodeHasNoPage() {
        assertEquals("undefined", js("typeof document"))
        assertFails { startCounter() }
    }
    // endregion

    @Test
    fun timersWaitForTheRunningCode(): Promise<Unit> = Promise { done, _ ->
        takeTurns { log -> done(log) }
    }.then { log: List<String> -> assertEquals(listOf("처음", "끝", "프로미스", "타이머"), log) }
}
