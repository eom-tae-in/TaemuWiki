package exercise.extensions

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ExtensionsTest {
    @Test
    fun emailKeepsOnlyTheFirstLetter() {
        assertEquals("d***@example.com", "daon@example.com".hideEmail())
        assertEquals("a***@b", "a@b".hideEmail())
        assertEquals("골뱅이 없음", "골뱅이 없음".hideEmail())
        assertEquals("@handle", "@handle".hideEmail())
    }

    @Test
    fun minutesAreReadAndWrittenThroughHourAndMinute() {
        val clock = Clock(1, 30)
        assertEquals(90, clock.minutesOfDay)
        clock.minutesOfDay = 125
        assertEquals(2 to 5, clock.hour to clock.minute)
        clock.minutesOfDay += 24 * 60
        assertEquals(2 to 5, clock.hour to clock.minute)
        clock.minutesOfDay = -1
        assertEquals(23 to 59, clock.hour to clock.minute)
    }

    @Test
    fun kindFollowsTheActualShape() {
        assertEquals(listOf("도형", "정사각형", "원"), kinds(listOf(Shape(), Square(), Circle())))
    }

    @Test
    fun secondToLastHandlesNullAndShortLists() {
        assertEquals("나", listOf("가", "나", "다").secondToLastOrNull())
        assertNull(listOf(1).secondToLastOrNull())
        assertNull(emptyList<Int>().secondToLastOrNull())
        assertNull((null as List<Int>?).secondToLastOrNull())
    }

    @Test
    fun invoiceIsBuiltInABlock() {
        val receipt = invoice {
            for (size in listOf("작은", "큰")) item("$size 라테", 4_000)
            discount(500)
            discount(500)
        }
        assertEquals("작은 라테 4000\n큰 라테 4000\n합계 7000", receipt.toString())
        assertEquals("쿠키 1000\n합계 0", invoice { item("쿠키", 1_000); discount(2_000) }.toString())
        assertEquals("합계 0", invoice { }.toString())
    }

    @Test
    fun memberIsRegisteredOnlyWithAName() {
        val log = mutableListOf<String>()
        val member = assertNotNull(register("  다온 ", log))
        assertEquals(listOf("다온", "1", "다온님 환영해요"), listOf(member.name, "${member.level}", member.greeting))
        assertNull(register("   ", log))
        assertNull(register(null, log))
        assertEquals(listOf("가입 다온"), log)
    }

    @Test
    fun greetingUsesTheWordsInContext() {
        val korean = words("안녕", "잘 가")
        val english = words("Hello", "Bye")
        assertEquals("안녕, 다온", context(korean) { greet("다온") })
        assertEquals(listOf("안녕, 다온", "잘 가, 다온", "Hello, 다온", "Bye, 다온"), visitAll(listOf(korean, english), "다온"))
        assertEquals(emptyList(), visitAll(emptyList(), "다온"))
    }

    private fun words(hello: String, bye: String): Words = object : Words {
        override fun hello(): String = hello
        override fun bye(): String = bye
    }
}
