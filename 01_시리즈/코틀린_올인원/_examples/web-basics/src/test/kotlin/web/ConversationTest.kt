package web

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class ConversationTest {
    private val server = CafeServer(Cafe()::answer)

    @AfterTest
    fun close() = server.close()

    @Test
    fun aRequestAndAReplyAreJustText() {
        val lines = talk(server.port, askLatte).lines()
        assertEquals("HTTP/1.1 200 OK", lines.first())
        assertContains(lines, "Content-type: text/plain; charset=utf-8")
        assertContains(lines, "Content-length: 7")
        assertEquals(listOf("", "5000원"), lines.takeLast(2))
    }

    @Test
    fun theFirstDigitTellsWhoShouldAct() {
        assertEquals(404, send(server.port, "GET", "/menu/juice").statusCode())
        assertEquals(400, send(server.port, "POST", "/orders", "juice").statusCode())
        assertEquals(404, send(server.port, "GET", "/toilet").statusCode())
    }

    @Test
    fun aFailureInsideTheServerDoesNotBecomeAStatusByItself() {
        val broken = CafeServer { error("주방에 불이 났어요") }
        broken.use { assertEquals("", talk(it.port, askLatte)) }
    }

    @Test
    fun postMakesANewOrderEachTimeAndDeleteEndsInTheSameState() {
        assertEquals("/orders/1", send(server.port, "POST", "/orders", "latte").headers().firstValue("location").get())
        assertEquals("/orders/2", send(server.port, "POST", "/orders", "latte").headers().firstValue("location").get())
        assertEquals(204, send(server.port, "DELETE", "/orders/1").statusCode())
        assertEquals(404, send(server.port, "DELETE", "/orders/1").statusCode())
    }
}
