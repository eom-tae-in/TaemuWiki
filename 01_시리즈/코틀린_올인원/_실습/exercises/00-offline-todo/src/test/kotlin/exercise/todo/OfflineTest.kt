package exercise.todo

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import exercise.todo.paper.PaperScreen
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.withContext

/** 화면에서 데이터베이스와 서버까지, 이어 붙여서 봐요. */
@OptIn(ExperimentalCoroutinesApi::class)
class OfflineTest {
    private val file = File.createTempFile("todo", ".db").apply { delete() }
    private val server = FakeServer()

    @AfterTest
    fun clean() = listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }

    /** 앱을 켜고, 일을 하고, 꺼요. */
    private suspend fun TestScope.app(block: suspend PaperScreen.() -> Unit) {
        val database = Room.databaseBuilder<TodoDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .build()
        val viewModel = TodoViewModel(StoredTodos(database.todos(), server))
        val paper = PaperScreen(this) { runCurrent() }
        paper.show {
            val ui by viewModel.uiState.collectAsState()
            TodoScreen(ui, viewModel::add, viewModel::toggle, viewModel::sync)
        }
        paper.block()
        paper.close()
        database.close()
    }

    /** 데이터베이스는 진짜 시간으로 돌아요. 화면이 이렇게 될 때까지 기다려요. */
    private suspend fun PaperScreen.waitFor(expected: String) {
        repeat(200) {
            frame()
            if (text() == expected) return
            withContext(Dispatchers.Default) { delay(10) }
        }
        assertEquals(expected, text())
    }

    @Test
    fun `6 - 끊긴 채로 넣고, 껐다 켜고, 이어지면 보낸다`() = mainTest {
        server.online = false
        app {
            type("우유 사기")
            click("추가")
            waitFor("(  )\n[추가]\n[○ 우유 사기 …]\n연결이 끊겼어요. 안 보낸 것 1개\n[다시 맞추기]")
        }
        app {
            waitFor("(  )\n[추가]\n[○ 우유 사기 …]\n연결이 끊겼어요. 안 보낸 것 1개\n[다시 맞추기]")
            server.online = true
            click("다시 맞추기")
            waitFor("(  )\n[추가]\n[○ 우유 사기]")
        }
        assertEquals(listOf("우유 사기"), server.stored.values.map { it.title })
    }
}
