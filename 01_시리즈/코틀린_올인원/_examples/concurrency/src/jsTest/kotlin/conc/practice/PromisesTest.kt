package conc.practice

import kotlinx.coroutines.test.runTest
import kotlin.js.Promise
import kotlin.test.Test
import kotlin.test.assertEquals

class PromisesTest {
    @Test
    fun crossesTheBorder() = runTest {
        assertEquals("메뉴: 라떼", readPage(menuForPage()))
        assertEquals("메뉴: 홍차", readPage(Promise.resolve("홍차")))
    }
}
