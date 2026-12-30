package libs

import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CopyCostTest {
    @Test
    fun sharingCostsFarLessForBigLists() {
        val (copying, sharing) = bytesForThousandAdds(100_000)
        assertTrue(copying > sharing * 1_000, "베끼기 $copying, 나눠 쓰기 $sharing")
    }

    @Test
    fun fieldIsSmallerThanObject() {
        val (asField, asObject) = bytesPerCounter()
        assertTrue(asField < asObject, "필드 $asField, 객체 $asObject")
    }

    @Test
    fun noVisitorIsLostAcrossThreads() {
        // region threads
        val counter = VisitorCounter()
        val seats = SeatMap(limit = 500)
        Executors.newFixedThreadPool(8).run {
            repeat(8) {
                execute { repeat(10_000) { counter.enter(); seats.sit() } }
            }
            shutdown()
            assertTrue(awaitTermination(10, TimeUnit.SECONDS))
        }
        assertEquals(80_001, counter.enter())
        assertEquals(500, seats.taken)
        // endregion
    }
}
