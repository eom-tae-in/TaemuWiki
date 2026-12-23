package interop

import interop.calling.*
import interop.library.BookStore
import interop.library.Member
import interop.library.Shelf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class CallingJavaTest {
    @Test
    fun gettersLookLikeProperties() = assertEquals("하늘, false", renameAndRest(Member("바다")))

    @Test
    fun platformTypeFailsWhereItIsUsed() {
        val error = assertFailsWith<NullPointerException> { nicknameLength(Member("바다")) }
        println("플랫폼 타입: ${error.message}")
        assertEquals("바다", nicknameOrName(Member("바다")))
        val strict = assertFailsWith<NullPointerException> { val name: String = Member("바다").findNickname(); name.length }
        println("받는 줄: ${strict.message}")
    }

    @Test
    fun annotatedJavaIsNullable() = assertEquals(0, memoLength(BookStore()))

    @Test
    fun shapes() = assertEquals(listOf("코루틴", "코틀린"), fillShelf(Shelf(), arrayOf("코틀린", "코루틴")))

    @Test
    fun readOnlyIsOnlyAView() {
        val shelf = Shelf().apply { putAll("코틀린") }
        val seen = titlesOf(shelf)
        val copy = safeCopy(shelf)
        addDirectly(shelf)
        assertEquals(listOf("코틀린", "몰래 넣은 책"), seen)
        assertEquals(listOf("코틀린"), copy)
        assertEquals("java.util.ArrayList", seen.javaClass.name)
    }

    @Test
    fun checkedExceptionIsNotForced() {
        assertEquals("", loadOrEmpty("없는 파일"))
        assertFailsWith<java.io.IOException> { Shelf.load("없는 파일") }
    }
}
