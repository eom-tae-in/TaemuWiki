package exercise.collections

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CollectionsTest {
    private val bread = Item("빵", 2, 1_500)
    private val milk = Item("우유", 1, 2_000)
    private val cheese = Item("치즈", 1, 5_000)

    private val orders = listOf(
        Order(1, "나리", listOf(milk, bread), paid = true),
        Order(2, "가온", listOf(cheese), paid = true),
        Order(3, "다온", listOf(cheese), paid = false),
        Order(4, "나리", listOf(bread), paid = true),
    )

    @Test
    fun namesOfPaidItems() {
        assertEquals(listOf("우유", "빵", "치즈"), paidItemNames(orders))
        assertEquals(emptyList(), paidItemNames(emptyList()))
    }

    @Test
    fun spendingPerCustomer() {
        assertEquals(mapOf("나리" to 8_000, "가온" to 5_000), spentByCustomer(orders))
    }

    @Test
    fun rankingBreaksTiesByName() {
        val tied = orders + Order(5, "가람", listOf(cheese), paid = true)
        assertEquals(listOf("나리", "가람", "가온"), topCustomers(tied, 5))
        assertEquals(listOf("나리", "가람"), topCustomers(tied, 2))
        assertEquals(emptyList(), topCustomers(emptyList(), 3))
    }

    @Test
    fun noOrdersIsNotSettled() {
        assertFalse(allSettled(orders))
        assertTrue(allSettled(orders.filter { it.paid }))
        assertFalse(allSettled(emptyList()))
    }

    @Test
    fun indexDoesNotLeak() {
        val index = TagIndex()
        index.add(1, listOf("시", "고전"))
        index.add(2, listOf("시"))
        val poems = index.postsOf("시")
        val snapshot = index.snapshot()
        index.add(3, listOf("시", "개발"))
        assertEquals(listOf(1, 2), poems)
        assertEquals(mapOf("시" to listOf(1, 2), "고전" to listOf(1)), snapshot)
        assertEquals(listOf(1, 2, 3), index.postsOf("시"))
        assertEquals(emptyList(), index.postsOf("역사"))
        assertEquals(setOf("시", "고전", "개발"), index.snapshot().keys)
    }

    @Test
    fun averagesOfSlidingWindow() {
        assertEquals(listOf(30.0, 40.0), movingAverages(listOf(10, 20, 60, 40), 3))
        assertEquals(emptyList(), movingAverages(listOf(10, 20), 3))
    }

    @Test
    fun collatzStopsAtOne() {
        assertEquals(listOf(6L, 3, 10, 5, 16, 8, 4, 2, 1), collatz(6).toList())
        assertEquals(listOf(1L), collatz(1).toList())
        assertEquals(listOf(27L, 82, 41), collatz(27).take(3).toList())
    }

    @Test
    fun configFromText() {
        val text = """
            # 서버 설정
            host = localhost

            port=8080
            query = a=1&b=2
            잘못된 줄
             = 이름 없음
            port = 9090
        """.trimIndent()
        assertEquals(mapOf("host" to "localhost", "port" to "9090", "query" to "a=1&b=2"), readConfig(text))
        assertEquals(emptyMap(), readConfig(""))
    }
}
