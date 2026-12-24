package clock

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class SignTest {
    @Test
    fun opensAtNineInKorea() {
        assertEquals("닫았어요 (8 시)", signAt(Instant.parse("2026-12-24T23:59:59Z")))
        assertEquals("열었어요 (9 시)", signAt(Instant.parse("2026-12-25T00:00:00Z")))
        assertEquals("닫았어요 (18 시)", signAt(Instant.parse("2026-12-25T09:00:00Z")))
    }
}
