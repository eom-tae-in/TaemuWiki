package core.meta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ReflectionBasicsTest {
    @Test
    fun classes() {
        assertEquals("Animal", written.simpleName)
        assertEquals("Cat", actual(Cat()))
        assertEquals(listOf(true, true, false, true), questions(Cat()))
        assertEquals(listOf("귤", "빵"), Box().pick(String::class))
        assertEquals(1, Box().pick(Animal::class).size)
        assertEquals("맞아요: 귤", castResult("귤", String::class))
        assertEquals("아니에요", castResult(3, String::class))
    }

    @Test
    fun propertiesAndTypes() {
        val books = listOf(Book("코틀린", 30_000), Book("커피", 12_000))
        assertEquals("title: 코틀린, 커피", column(books, Book::title))
        assertEquals("price: 30000, 12000", column(books, Book::price))
        assertTrue(typesDiffer())
    }
}

class StandardAnnotationsTest {
    @Test
    fun all() {
        @Suppress("DEPRECATION")
        assertEquals("안녕, 바다", sayHello("바다"))
        assertEquals(3, mapOf<String, Any>("a" to 3).getAs<Int>("a"))
        assertEquals("떡국", menuOfTheDay())
    }
}

class ContractsTest {
    @Test
    fun conditions() {
        assertEquals("2글자 이름표", nameTag("바다"))
        assertEquals("빈 이름표", nameTag(null))
        assertEquals("4500원 영수증", receipt(Paid(4_500)))
        assertFailsWith<IllegalStateException> { receipt(Waiting("카드 확인 중")) }
        assertEquals(2, shortName(" 바다 "))
        assertEquals(2, lengthIfText("바다"))
        assertEquals(0, lengthIfText(3))
    }

    @Test
    fun blockRunsInPlace() {
        val log = mutableListOf<String>()
        assertEquals(6_000, total(log))
        assertEquals(listOf("합계 시작", "합계 끝"), log)
    }
}
