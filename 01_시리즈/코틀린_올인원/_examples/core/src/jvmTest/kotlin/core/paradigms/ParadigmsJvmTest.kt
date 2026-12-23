package core.paradigms

import java.lang.reflect.Modifier
import kotlin.test.Test
import kotlin.test.assertEquals

class ParadigmsJvmTest {
    @Test
    fun classesAreFinalUnlessOpened() {
        fun isFinal(type: Class<*>): Boolean = Modifier.isFinal(type.modifiers)
        assertEquals(listOf(true, true, false), listOf(isFinal(SeatMap::class.java), isFinal(Profile::class.java), isFinal(Report::class.java)))
    }

    @Test
    fun readOnlyListCanBeCastBack() {
        val leaky = LeakyPlaylist(mutableListOf("봄"))
        (leaky.songs as MutableList<String>) += "여름"
        assertEquals(2, leaky.songs.size)
    }
}
