package conc.channels

import conc.logOf
import conc.timed
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ChannelTest {
    @Test
    fun capacityDecidesWhenSendWaits() = runTest {
        assertEquals(
            listOf(
                "100 구움 1", "100 올림 1", "100 포장 1", "200 구움 2", "350 포장 2", "350 올림 2", "450 구움 3",
                "600 포장 3", "600 올림 3", "700 구움 4", "850 포장 4", "850 올림 4", "1100 마감",
            ),
            timed { bakery(Channel.RENDEZVOUS, it) },
        )
        assertEquals(
            listOf(
                "100 구움 1", "100 올림 1", "100 포장 1", "200 구움 2", "200 올림 2", "300 구움 3", "350 포장 2",
                "350 올림 3", "450 구움 4", "600 포장 3", "600 올림 4", "850 포장 4", "1100 마감",
            ),
            timed { bakery(1, it) },
        )
    }

    @Test
    fun conflatedDropsAndUnlimitedPilesUp() = runTest {
        val neverWaits = listOf(
            "100 구움 1", "100 올림 1", "100 포장 1", "200 구움 2", "200 올림 2", "300 구움 3", "300 올림 3",
        )
        assertEquals(
            neverWaits + listOf("350 포장 3", "400 구움 4", "400 올림 4", "600 포장 4", "850 마감"),
            timed { bakery(Channel.CONFLATED, it) },
        )
        assertEquals(
            neverWaits + listOf("350 포장 2", "400 구움 4", "400 올림 4", "600 포장 3", "850 포장 4", "1100 마감"),
            timed { bakery(Channel.UNLIMITED, it) },
        )
    }

    @Test
    fun handOverAndShare() = runTest {
        assertEquals(listOf("포장: 식빵", "포장: 바게트", "오늘 빵은 끝"), logOf { handOver(it) })
        assertEquals(listOf("0 민지 1", "0 준호 2", "100 민지 3", "100 준호 4", "200 민지 5"), timed { twoPackers(it) })
    }

    @Test
    fun closing() = runTest {
        assertEquals(listOf("더는 못 올려요", "남은 빵 1, 2", "더는 없어요", "닫힘? true"), logOf { afterClose(it) })
        assertEquals(listOf("선반째 치웠어요"), logOf { cancelShelf(it) })
        assertEquals(listOf("빵 1", "오븐이 고장 났어요"), logOf { closeWithCause(it) })
        assertEquals(listOf("0 빵 1", "10000 10초를 기다려도 안 끝남"), timed { forgotToClose(it) })
    }

    @Test
    fun withoutSuspending() = assertEquals(listOf("실패", "성공", "실패", "성공", "닫힘"), withoutWaiting())

    @Test
    fun overflowRules() = runTest {
        assertEquals(listOf(4, 5), overflowing(BufferOverflow.DROP_OLDEST))
        assertEquals(listOf(1, 2), overflowing(BufferOverflow.DROP_LATEST))
        assertEquals(listOf("버려짐 2", "3 성공? true", "남은 것 1"), logOf { droppedSilently(it) })
        assertFailsWith<IllegalArgumentException> { Channel<Int>(Channel.CONFLATED, BufferOverflow.DROP_LATEST) }
    }

    @Test
    fun howManyFit() {
        assertEquals(64, fits(Channel(Channel.BUFFERED)))
        assertEquals(0, fits(Channel()))
        assertEquals(5, fits(Channel(5)))
        assertEquals(1000, fits(Channel(Channel.RENDEZVOUS, BufferOverflow.DROP_OLDEST)))
    }

    @Test
    fun undeliveredElements() = runTest {
        assertEquals(listOf("쟁반 1 씀", "쟁반 1 반납", "쟁반 3 반납", "쟁반 2 반납"), logOf { undelivered(it) })
        assertEquals(listOf("쟁반 1 반납", "굽는 사람은 퇴근"), logOf { senderCancelled(it) })
    }

    @Test
    fun pipelines() = runTest {
        assertEquals(
            listOf("100 반죽1→빵 포장", "200 반죽2→빵 포장", "300 반죽3→빵 포장", "400 끝"),
            timed { pipeline(it) },
        )
        assertEquals((1..6).map { "${it * 100} 1번 오븐 반죽$it" }, timed { fanOut(1, it) })
        assertEquals(
            listOf(
                "100 1번 오븐 반죽1", "100 2번 오븐 반죽2", "100 3번 오븐 반죽3",
                "200 1번 오븐 반죽4", "200 2번 오븐 반죽5", "200 3번 오븐 반죽6",
            ),
            timed { fanOut(3, it) },
        )
        assertEquals(listOf("100 오븐 빵", "160 튀김 빵", "200 오븐 빵", "300 오븐 빵", "320 튀김 빵"), timed { fanIn(it) })
    }

    @Test
    fun stoppingProducers() = runTest {
        assertEquals(listOf("반죽1", "반죽2", "반죽하는 사람 퇴근"), logOf { stopEarly(it) })
        assertEquals(emptyList(), burnTheFirst(useConsumeEach = true))
        assertEquals(listOf(2, 3, 4), burnTheFirst(useConsumeEach = false))
        assertEquals(listOf("가게까지 전해짐: 태웠어요"), logOf { ovenFails(it) })
    }

    @Test
    fun channelAndFlow() = runTest {
        assertEquals(listOf("10 민지 1", "20 준호 2", "30 민지 3"), timed { byChannel(it) })
        assertEquals(
            listOf("10 민지 1", "10 준호 1", "20 민지 2", "20 준호 2", "30 민지 3", "30 준호 3"),
            timed { bySharedFlow(it) },
        )
        val photos = (1..7).map { "사진$it" }
        val expected = photos.map { "작은 $it" }.toSet()
        assertEquals(listOf("300 true"), timed { it += "${shrinkByChannel(photos).toSet() == expected}" })
        assertEquals(listOf("300 true"), timed { it += "${shrinkByFlow(photos).toSet() == expected}" })
        assertEquals(listOf("첫 번째 [편지]", "두 번째는 안 돼요"), logOf { collectTwice(it) })
    }
}
