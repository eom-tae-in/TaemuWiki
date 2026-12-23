package exercise.migration

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InteropTest {
    @Test
    fun javaSeesThreeConstructors() =
        assertEquals(listOf(2, 3, 4), OrderLine::class.java.constructors.map { it.parameterCount }.filter { it < 5 }.sorted())

    @Test
    fun javaSeesStaticMembers() {
        assertTrue(Modifier.isStatic(OrderReader::class.java.getMethod("read", String::class.java, Map::class.java).modifiers))
        assertTrue(Modifier.isStatic(OrderReader::class.java.getField("MAX_LINES").modifiers))
    }

    @Test
    fun javaMustCatchTheException() {
        val read = OrderReader::class.java.getMethod("read", String::class.java, Map::class.java)
        assertContains(read.exceptionTypes, OrderFormatException::class.java)
    }

    @Test
    fun missingNameStopsAtTheBorder() =
        assertEquals("손님", Receipt.of(MemberBook(emptyMap()), 7, emptyList()).owner)
}
