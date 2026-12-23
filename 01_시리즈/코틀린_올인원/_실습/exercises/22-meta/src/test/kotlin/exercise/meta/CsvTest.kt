package exercise.meta

import kotlin.reflect.KFunction1
import kotlin.reflect.full.findAnnotation
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class CsvTest {
    private val rows = listOf(Student(3, "바다", "파도", "1234"), Student(1, "하늘", null, "5678"))

    @Test
    fun `문제 1 - 프로퍼티에만 붙는다`() {
        val target = assertNotNull(Column::class.findAnnotation<Target>(), "@Target이 없어요")
        assertEquals(listOf(AnnotationTarget.PROPERTY), target.allowedTargets.toList())
    }

    @Test
    fun `문제 2 - 순서대로, 표시가 있는 것만`() {
        assertEquals(listOf("name", "grade", "nickname"), columns(Student::class).map { it.name })
    }

    @Test
    fun `문제 3 - 제목과 값`() {
        assertEquals("이름,학년,별명\n바다,3,파도\n하늘,1,", csv(Student::class, rows))
        assertEquals("이름,학년,별명", csv(Student::class, emptyList()))
    }

    @Test
    fun `문제 4 - 클래스를 적지 않는다`() {
        assertEquals(csv(Student::class, rows), csv<Student>(rows))
    }

    @Test
    fun `문제 5 - 칸으로 객체를 만든다`() {
        val student = studentOf(mapOf("이름" to "바다", "학년" to "3"))
        assertEquals(listOf("바다", 3, null, "0000"), listOf(student.name, student.grade, student.nickname, student.pin))
        val failure = assertFailsWith<IllegalArgumentException> { studentOf(mapOf("학년" to "3")) }
        assertContains(failure.message.orEmpty(), "이름")
    }

    @Test
    fun `문제 6 - 떠나보낼 준비`() {
        @Suppress("DEPRECATION")
        val old: KFunction1<List<Student>, String> = ::toCsv
        val notice = assertNotNull(old.findAnnotation<Deprecated>(), "@Deprecated가 없어요")
        assertEquals("csv(rows)", notice.replaceWith.expression)
        assertEquals(DeprecationLevel.WARNING, notice.level)
        assertEquals(csv(Student::class, rows), old(rows))
        assertNull(::studentOf.findAnnotation<Deprecated>())
    }
}
