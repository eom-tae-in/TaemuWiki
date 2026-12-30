package till

import ledger.record
import kotlin.test.Test
import kotlin.test.assertEquals

class TillTest {
    @Test
    fun recordsWithTheVersionTheLibraryAskedFor() = assertEquals("장부에 9000원", record(9000))
}
