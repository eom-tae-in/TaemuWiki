package store

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import java.io.File
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield

// 노트: 59-12
class MenuStoreTest {
    private val file = File.createTempFile("menu", ".db").apply { delete() }

    // region open
    private fun open(): MenuDatabase =
        Room.databaseBuilder<MenuDatabase>(name = file.absolutePath)
            .setDriver(BundledSQLiteDriver())
            .build()
    // endregion

    @AfterTest
    fun clean() {
        listOf("", "-wal", "-shm", ".lck").forEach { File(file.path + it).delete() }
    }

    // region query
    @Test
    fun theQueryPicksTheCheapOnes() = runTest {
        val db = open()
        db.menus().put(listOf(MenuRow("라테", 4500), MenuRow("모카", 5000)))
        db.menus().put(listOf(MenuRow("모카", 4000)))

        assertEquals(
            listOf(MenuRow("모카", 4000), MenuRow("라테", 4500)),
            db.menus().upTo(4500),
        )
        db.close()
    }
    // endregion

    // region live
    @Test
    fun theListTellsWhenARowChanges() = runTest {
        val db = open()
        val seen = mutableListOf<List<String>>()
        val watching = launch {
            db.menus().all().take(2)
                .collect { rows -> seen += rows.map { it.name } }
        }
        while (seen.isEmpty()) yield()

        db.menus().put(listOf(MenuRow("라테", 4500)))
        watching.join()

        assertEquals(listOf(emptyList(), listOf("라테")), seen)
        db.close()
    }
    // endregion

    // region offline
    @Test
    fun theMenuIsThereWithoutTheServer() = runTest {
        val latte = Menu("라테", 4500)
        val yesterday = open()
        val online = MenuRepository({ listOf(latte) }, yesterday.menus())
        assertTrue(online.refresh())
        yesterday.close()

        val today = open()   // 앱을 다시 켰어요
        val offline = MenuRepository({ throw IOException() }, today.menus())
        assertFalse(offline.refresh())
        assertEquals(listOf(latte), offline.menus.first())
        today.close()
    }
    // endregion
}
