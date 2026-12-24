package cafe

import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals

class HandyTest {
    // region temp
    @Test
    fun writesReceipt(@TempDir folder: Path) {
        val file = folder.resolve("receipt.txt")
        file.writeText("라떼 4500")
        assertEquals("라떼 4500", file.readText())
    }
    // endregion

    // region tag
    @Test
    @Tag("slow")
    fun wholeYearReport() = assertEquals(365, (1..365).count())
    // endregion
}
