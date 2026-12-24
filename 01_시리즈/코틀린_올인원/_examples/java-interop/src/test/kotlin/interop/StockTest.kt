package interop

import interop.review.Counter
import interop.review.OldStock
import interop.review.Stock
import kotlin.test.Test
import kotlin.test.assertEquals

class StockTest {
    @Test
    fun javaCallsKotlinThatCallsJava() {
        assertEquals("다 떨어짐 [모카], 곧 떨어짐 [라떼, 모카]", Counter.morning(listOf("라떼 3", "모카 0", "차 20")))
        assertEquals("못 읽은 줄: 라떼 셋", Counter.morning(listOf("라떼 셋")))
    }

    @Test
    fun missingMenuIsZeroNotNull() {
        assertEquals(0, Stock(OldStock()).countOf("없는 메뉴"))
        assertEquals(Stock.MAX, Stock.load(listOf("물 500")).countOf("물"))
    }
}
