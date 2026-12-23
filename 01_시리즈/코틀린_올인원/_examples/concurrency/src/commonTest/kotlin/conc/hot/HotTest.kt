package conc.hot

import conc.logOf
import conc.timed
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class HotTest {
    @Test
    fun coldStartsForEach() = runTest {
        assertEquals(
            listOf(
                "0 파일: 봄", "0 민지: 봄", "100 파일: 여름", "100 민지: 여름", "150 파일: 봄", "150 준호: 봄",
                "200 파일: 가을", "200 민지: 가을", "250 파일: 여름", "250 준호: 여름", "350 파일: 가을", "350 준호: 가을",
            ),
            timed { playFile(it) },
        )
    }

    @Test
    fun hotGoesOn() = runTest {
        assertEquals(
            listOf(
                "0 방송국: 봄", "100 방송국: 여름", "100 민지: 여름", "200 방송국: 가을", "200 민지: 가을", "200 준호: 가을",
                "300 방송이 끝났는데 민지는 듣는 중? true",
            ),
            timed { playRadio(it) },
        )
    }

    @Test
    fun stateSubscribers() = runTest {
        assertEquals(
            listOf("0 민지: 0", "100 전광판: 1", "100 민지: 1", "200 전광판: 1", "300 전광판: 2", "300 민지: 2", "400 준호: 2"),
            timed { watchScore(it) },
        )
        assertEquals(
            listOf("0 민지: 0", "100 전광판: 1", "200 전광판: 2", "250 민지: 2", "300 전광판: 3", "400 전광판: 4", "500 민지: 4"),
            timed { watchSlowly(it) },
        )
    }

    @Test
    fun chatSubscribers() = runTest {
        val before = listOf(
            "100 보냄: 안녕", "100 민지: 안녕", "200 보냄: 안녕", "200 민지: 안녕", "300 보냄: 밥 먹자", "300 민지: 밥 먹자",
        )
        val after = listOf("500 보냄: 갈게", "500 민지: 갈게", "500 준호: 갈게")
        assertEquals(before + after, timed { chat(replay = 0, log = it) })
        assertEquals(before + listOf("400 준호: 안녕", "400 준호: 밥 먹자") + after, timed { chat(replay = 2, log = it) })
    }

    @Test
    fun stateFlows() = runTest {
        assertEquals(listOf(0, 2, 2), readNow())
        val model = CartModel()
        model.add("사과")
        model.useCoupon()
        assertEquals(Cart(listOf("사과"), coupon = true), model.cart.value)
        assertEquals(listOf("[사과]"), mutableTrap())
        assertEquals(listOf("[사과]", "[사과, 배]"), immutableList())
        assertEquals(listOf("0 : 0", "1 : 0", "1 : 1"), derivedScores())
        assertEquals(listOf("점수 3", "아직 보는 중: true"), logOf { neverEnds(it) })
        val score = MutableStateFlow(1)
        launch { score.value = 5 }
        assertEquals(5, waitForWin(score))
    }

    @Test
    fun thereAndBackIsNotSeen() = runTest {
        val score = MutableStateFlow(1)
        val seen = mutableListOf<Int>()
        backgroundScope.launch { score.collect { seen += it; delay(100.milliseconds) } }
        delay(50.milliseconds)
        score.value = 2
        score.value = 1
        delay(200.milliseconds)
        assertEquals(listOf(1), seen)
    }

    @Test
    fun sharedFlows() = runTest {
        assertEquals(listOf("1반 수업 시작", "2반 수업 시작", "1반 점심", "2반 점심"), logOf { ringThree(it) }.sortedBy { it.substringAfter("반 ") != "수업 시작" })
        assertEquals(
            listOf("10 빠름 1", "10 빠름 2", "110 느림 1", "110 빠름 3", "210 느림 2", "210 빠름 4", "310 느림 3", "310 다 보냄", "410 느림 4"),
            timed { slowListener(0, BufferOverflow.SUSPEND, it) },
        )
        assertEquals(
            listOf("다 보냄", "빠름 1", "빠름 2", "빠름 3", "빠름 4", "느림 1", "느림 2", "느림 3", "느림 4"),
            logOf { slowListener(4, BufferOverflow.SUSPEND, it) },
        )
        assertEquals(listOf("다 보냄", "빠름 4", "느림 4"), logOf { slowListener(1, BufferOverflow.DROP_OLDEST, it) })
        assertEquals(listOf(true, false, true, false), tryEmits())
        assertEquals(listOf("0 듣는 사람 0명", "100 받음 첫 소식"), timed { whenSomeoneComes(it) })
        assertEquals(listOf("물어봄", "(기다리는 중)"), logOf { askAfterReady(it) })
    }

    @Test
    fun sharing() = runTest {
        assertEquals(listOf("온도계 연결", "온도계 연결", "온도계 끊음", "온도계 끊음"), logOf { twoScreensCold(it) })
        assertEquals(
            listOf("0 처음 값 null", "0 온도계 연결", "150 지금 값 21", "1150 1초 뒤에도 연결됨", "5150 온도계 끊음", "6150 남은 값 71"),
            timed { twoScreensShared(it) },
        )
        assertEquals(
            listOf("0 온도계 연결", "100 화면 켬", "200 화면 끔", "300 범위 끝", "300 온도계 끊음"),
            timed { strategy(SharingStarted.Eagerly, it) },
        )
        assertEquals(
            listOf("100 화면 켬", "100 온도계 연결", "200 화면 끔", "300 범위 끝", "300 온도계 끊음"),
            timed { strategy(SharingStarted.Lazily, it) },
        )
        assertEquals(
            listOf("100 화면 켬", "100 온도계 연결", "200 화면 끔", "200 온도계 끊음", "300 범위 끝"),
            timed { strategy(SharingStarted.WhileSubscribed(), it) },
        )
        assertEquals(listOf("온도계 연결", "온도계 연결", "두 번 물어봄", "온도계 끊음", "온도계 끊음"), logOf { callTwice(it) })
        val sharing = TestScope(testScheduler)
        assertEquals(20, firstDegree(sharing, mutableListOf()).value)
        sharing.cancel()
    }

    @Test
    fun events() = runTest {
        assertEquals(listOf("첫 화면: 저장했어요", "돌린 화면: 저장했어요"), logOf { byState(it) })
        assertEquals(listOf("첫 화면: 저장했어요"), logOf { byShared(it) })
        assertEquals(listOf("첫 화면: 저장했어요", "돌린 화면: 저장했어요"), logOf { byChannel(it) })
        assertEquals(
            listOf("첫 화면: 1번 저장했어요", "돌린 화면: 2번 저장했어요", "남은 알림 0개"),
            logOf { byConsumedState(it) },
        )
    }
}
