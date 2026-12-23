package conc.channels

import conc.logOf
import conc.timed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class ChannelReviewTest {
    @Test
    fun quizzes() = runTest {
        assertEquals(0 to emptyList(), quizFits(Channel()))
        assertEquals(3 to listOf(1, 2, 3), quizFits(Channel(3)))
        assertEquals(5 to listOf(5), quizFits(Channel(Channel.CONFLATED)))
        assertEquals(5 to listOf(1, 2), quizFits(Channel(2, BufferOverflow.DROP_LATEST)))
        assertEquals(listOf("넣기 false", "가", "나", "꺼내기 true"), logOf { quizClose(it) })
        assertEquals(listOf("빠른 사람", "느린 사람: 닫혀 있어요"), logOf { quizWhoCloses(it) })
    }

    @Test
    fun urgentGoesFirst() = runTest {
        val log = timed { log ->
            coroutineScope {
                val room = PrintRoom(this) { delay(100.milliseconds) }
                launch { log += room.request("보고서", 3) }
                launch { log += room.request("사진", 2) }
                launch { delay(50.milliseconds); log += room.request("입장권", 1, isUrgent = true) }
                delay(60.milliseconds)
                room.close()
                log += "접수 마감"
            }
        }
        assertEquals(listOf("60 접수 마감", "300 보고서 3쪽", "400 입장권 1쪽", "600 사진 2쪽"), log)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun closedRoomLetsGo() = runTest {
        val roomJob = Job()
        val room = PrintRoom(CoroutineScope(coroutineContext + roomJob)) { delay(100.milliseconds) }
        val waiting = CoroutineScope(coroutineContext + Job()).async { room.request("보고서", 3) }
        runCurrent()
        roomJob.cancel()
        assertFailsWith<CancellationException> { waiting.await() }
        assertTrue(roomJob.isCancelled)
    }
}
