package interop

import interop.client.JavaClient
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class JavaClientTest {
    @Test
    fun javaSeesKotlin() {
        val seen = JavaClient.run()
        assertEquals("코틀린 이…", seen["before"])
        assertEquals("코틀린 이…", seen["after"])
        assertEquals("새 책 3/5", seen["members"])
        assertEquals("", seen["load"])
        assertEquals("안녕, 사서", seen["greet"])
        assertEquals("3", seen["isbn"])
        assertEquals(14, seen["days"])
    }

    @Test
    fun nullStopsAtTheDoor() {
        val error = assertFailsWith<NullPointerException> { JavaClient.callWithNull() }
        println("문 앞: ${error.message}")
    }
}
