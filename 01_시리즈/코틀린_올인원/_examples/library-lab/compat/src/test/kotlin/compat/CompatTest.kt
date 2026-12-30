package compat

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class CompatTest {
    // region golden
    @Test
    fun matchesTheTableInTheNotes() {
        val recorded = File(System.getProperty("compat.table")).readLines()
        assertEquals(recorded, cases().map { measure(it).toString() })
    }
    // endregion
}
