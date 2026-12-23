package conc.basics

import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals

class JsEventLoopTest {
    @Test
    fun promiseBeforeTimer(): Promise<Unit> = jsOrder().then { log ->
        assertEquals(listOf("지금 하던 일", "약속", "타이머"), log)
    }
}
