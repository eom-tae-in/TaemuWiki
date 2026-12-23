package exercise.migration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** 동작 테스트는 자바일 때도 통과해요. 옮긴 뒤에도 그대로 통과해야 해요. */
class MigrationTest {
    private val prices = mapOf("라떼" to 5_000, "모카" to 6_000)
    private val members = MemberBook(mapOf(1 to "하늘"))
    private val counter = Counter(members, prices)

    @Test
    fun `동작 1 - 자바 계산대가 영수증을 낸다`() {
        assertEquals("하늘: 라떼 3잔, 모카 1잔, 합계 21,000원", counter.order(1, "라떼*2, 모카, 라떼"))
    }

    @Test
    fun `동작 2 - 이름을 모르면 손님이라고 적는다`() {
        assertEquals("손님: 모카 1잔, 합계 6,000원", counter.order(2, "모카"))
    }

    @Test
    fun `동작 3 - 끝에 남은 쉼표는 봐준다`() {
        assertEquals("하늘: 라떼 1잔, 합계 5,000원", counter.order(1, "라떼,,"))
    }

    @Test
    fun `동작 4 - 가운데가 비면 알려 준다`() {
        assertEquals("다시 적어 주세요. 없는 메뉴예요: ", counter.order(1, "라떼,,모카"))
    }

    @Test
    fun `동작 5 - 이상한 주문의 까닭을 알려 준다`() {
        assertEquals("다시 적어 주세요. 주문이 비었어요", counter.order(1, " "))
        assertEquals("다시 적어 주세요. 없는 메뉴예요: 녹차", counter.order(1, "라떼, 녹차"))
        assertEquals("다시 적어 주세요. 개수가 이상해요: 둘", counter.order(1, "라떼*둘"))
        assertEquals("한 번에 5줄까지예요", counter.order(1, List(6) { "라떼" }.joinToString()))
        assertFailsWith<IllegalArgumentException> { OrderLine("라떼", 5_000, 0) }
    }

    @Test
    fun `동작 6 - 주문 한 줄은 내용으로 견준다`() {
        assertEquals(OrderLine("라떼", 5_000), counter.sample())
        assertEquals(OrderLine("라떼", 5_000).hashCode(), counter.sample().hashCode())
        assertNotEquals(OrderLine("라떼", 5_000, 1, "얼음 빼고"), counter.sample())
        assertEquals(OrderLine("라떼", 5_000, 2, "얼음 빼고"), counter.oneMore(OrderLine("라떼", 5_000, 1, "얼음 빼고")))
    }

    @Test
    fun `동작 7 - 영수증은 만든 뒤에 바뀌지 않는다`() {
        val lines = mutableListOf(OrderLine("라떼", 5_000))
        val receipt = Receipt.of(members, 1, lines)
        lines += OrderLine("모카", 6_000)
        assertEquals(5_000, receipt.total)
        assertEquals(1, receipt.lines.size)
    }

    @Test
    fun `동작 8 - 같은 주문인지 내용으로 견준다`() {
        val lines = { listOf(OrderLine("라떼", 5_000, 2)) }
        assertTrue(Receipt.of(members, 1, lines()).sameOrder(Receipt.of(members, 1, lines())))
        assertFalse(Receipt.of(members, 1, lines()).sameOrder(Receipt.of(members, 2, lines())))
    }

    @Test
    fun `전환 - 네 파일이 코틀린이 됐다`() {
        val stillJava = listOf(OrderFormatException::class, OrderLine::class, OrderReader::class, Receipt::class)
            .filterNot { it.java.isAnnotationPresent(Metadata::class.java) }
            .map { it.java.simpleName }
        assertEquals(emptyList(), stillJava, "아직 자바예요")
    }

    @Test
    fun `전환 - 주문 한 줄은 데이터 클래스다`() {
        val copies = OrderLine::class.java.declaredMethods.filter { it.name == "copy" }
        assertEquals(1, copies.size, "data class로 옮겨 봐요")
    }
}
