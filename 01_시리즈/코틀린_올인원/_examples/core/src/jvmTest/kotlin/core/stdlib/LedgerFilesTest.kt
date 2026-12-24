package core.stdlib

import java.io.IOException
import java.nio.charset.MalformedInputException
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class LedgerFilesTest {
    private val folder = createTempDirectory()

    @OptIn(kotlin.io.path.ExperimentalPathApi::class)
    @AfterTest
    fun clean() = folder.deleteRecursively()

    @Test
    fun writesAddsAndSums() {
        val file = writeDay(folder, "12-24", listOf("라테 5000", "버스 1500"))
        addLine(file, "빵 3200")
        assertEquals(listOf("라테 5000", "버스 1500", "빵 3200"), file.readLines())
        assertEquals(9_700, dayTotal(file))
        writeDay(folder, "12-24", listOf("차 4000"))
        assertEquals("차 4000\n", file.readText())
    }

    @Test
    fun linesLiveOnlyInsideTheBlock() {
        val file = writeDay(folder, "12-24", listOf("라테 5000"))
        assertFailsWith<IOException> { leakedLines(file).toList() }
    }

    @Test
    fun replacingLeavesNoDraft() {
        val file = writeDay(folder, "12-24", listOf("라테 5000"))
        replaceText(file, "차 4000\n")
        assertEquals("차 4000\n", file.readText())
        assertEquals(listOf("12-24.txt"), folder.listDirectoryEntries().map { it.name })
        assertEquals("", textOrEmpty(folder.resolve("12-25.txt")))
    }

    // region encoding
    @Test
    fun theWrongEncodingMayFailOrMayNot() {
        val file = folder.resolve("old.txt")
        file.writeText("라테 5000", charset("EUC-KR"))
        assertEquals("라테 5000", file.readText(charset("EUC-KR")))
        assertEquals("\uFFFD\uFFFD\uFFFD\uFFFD 5000", file.readText())
        assertFailsWith<MalformedInputException> { file.readLines() }
    }
    // endregion
}
