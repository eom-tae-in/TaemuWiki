package libs

import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlaylistTest {
    @Test
    fun oldListStays() =
        assertEquals("[[바다, 산], [바다, 산, 강]]", oldAndNew().toString())

    @Test
    fun undoGoesBack() {
        // region undo
        val editor = PlaylistEditor()
        editor.change { it.adding("바다") }
        editor.change { it.adding("산") }
        editor.change { it.removing("바다") }
        assertEquals(listOf("산"), editor.songs)

        editor.undo()
        assertEquals(listOf("바다", "산"), editor.songs)
        // endregion
        repeat(5) { editor.undo() }
        assertTrue(editor.songs.isEmpty())
    }

    @Test
    fun manyChangesAtOnce() {
        val before = persistentListOf("바다")
        assertEquals(listOf("노래 1", "노래 2"), addMany(before, 2))
        assertEquals(listOf("바다"), before)
    }

    @Test
    fun orderDependsOnTheFactory() {
        assertEquals(listOf("산", "바다", "강"), orderKept())
        assertEquals(setOf("강", "바다", "산"), orderNotPromised())
    }

    @Test
    fun copiesFromMutableButNotAgain() {
        val (fixed, same) = copiedOnce(mutableListOf("바다"))
        assertEquals(listOf("바다"), fixed)
        assertTrue(same)
    }

    @Test
    fun mutableInsideStillChanges() =
        assertEquals(listOf(listOf("바다", "산")), stillChanges())

    @Test
    fun equalsToOrdinaryList() {
        assertEquals(listOf("바다", "강"), withPlus(fromList(listOf("바다"))))
        assertTrue(persistentListOf("바다") == listOf("바다"))
    }
}
