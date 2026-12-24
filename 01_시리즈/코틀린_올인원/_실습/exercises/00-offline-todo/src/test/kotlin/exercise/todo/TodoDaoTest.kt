package exercise.todo

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

class TodoDaoTest {
    private val database = memoryDatabase()
    private val dao = database.todos()

    @AfterTest
    fun close() = database.close()

    @Test
    fun `1 - 뒤집을 때마다 version이 는다`() = runTest {
        dao.add(TodoRow("a", "우유 사기"))
        dao.toggle("a")
        assertEquals(TodoRow("a", "우유 사기", done = true, version = 2), dao.all().first().single())

        dao.toggle("a")
        assertEquals(TodoRow("a", "우유 사기", done = false, version = 3), dao.all().first().single())
    }

    @Test
    fun `1 - 안 보낸 것만 고른다`() = runTest {
        listOf("a", "b", "c").forEach { dao.add(TodoRow(it, "할 일 $it")) }
        dao.markSent("b", version = 1)

        assertEquals(listOf("a", "c"), dao.unsent().map { it.id })
    }

    @Test
    fun `1 - 옛 version을 보냈으면 아직 안 보낸 것이다`() = runTest {
        dao.add(TodoRow("a", "우유 사기"))
        dao.toggle("a")
        dao.markSent("a", version = 1)

        assertEquals(listOf("a"), dao.unsent().map { it.id })
    }
}
