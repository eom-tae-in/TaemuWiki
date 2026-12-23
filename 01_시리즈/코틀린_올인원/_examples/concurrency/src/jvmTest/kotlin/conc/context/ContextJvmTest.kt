package conc.context

import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals

class ContextJvmTest {
    @Test
    fun screenThreadStaysFree() {
        val blocked = mutableListOf<String>().also { shrinkOnScreen(it) }
        val main = Thread.currentThread().name.substringBefore(" @")
        assertEquals(listOf("사진: 줄이기 시작", "사진: ${main}에서 줄임", "단추: 눌림"), blocked)
        val free = mutableListOf<String>().also { shrinkOffScreen(it) }
        assertEquals(listOf("사진: 줄이기 시작", "단추: 눌림", "사진: DefaultDispatcher에서 줄임"), free)
    }

    @Test
    fun parallelismLimits() = runBlocking {
        val cores = maxOf(2, Runtime.getRuntime().availableProcessors())
        assertLimit(cores) { mostAtOnce(Dispatchers.Default) }
        assertLimit(maxOf(64, cores)) { mostAtOnce(Dispatchers.IO) }
        assertLimit(2) { mostAtOnce(Dispatchers.Default.limitedParallelism(2), tasks = 20) }
        assertLimit(100) { mostAtOnce(Dispatchers.IO.limitedParallelism(100)) }
    }

    /** 컴퓨터가 바쁘면 스레드가 늦게 떠서 한 번에는 한도까지 못 찰 수 있다. 한도를 넘는 일은 한 번도 없어야 한다 */
    private suspend fun assertLimit(limit: Int, measure: suspend () -> Int) {
        val measured = List(5) { measure() }
        assertEquals(limit, measured.max(), "잰 값: $measured")
    }

    @Test
    fun unconfinedResumesElsewhere() = runBlocking {
        val (before, after) = unconfinedJumps()
        assertEquals("멈추기 전: ${Thread.currentThread().name.substringBefore(" @")}", before)
        assertEquals("멈춘 뒤: kotlinx.coroutines.DefaultExecutor", after)
    }

    @Test
    fun namesAppearInDebugMode() {
        val lines = namedWork().map { it.replace(Regex("#\\d+"), "#n").replace(Regex("^\\[.* @"), "[스레드 @") }
        assertEquals(
            listOf("[스레드 @가게#n] 문 열기", "[스레드 @가게#n] 커피 나옴", "[스레드 @빵 굽기#n] 빵 나옴", "[스레드 @가게#n] 합계 12"),
            lines,
        )
        val described = runBlocking {
            var text = ""
            launch(CoroutineName("주문 7")) { text = describeMyself() }.join()
            text
        }
        assertEquals("\"주문 7#n\":StandaloneCoroutine{Active}", described.replace(Regex("#\\d+"), "#n"))
    }

    @Test
    fun threadLocalsNeedAnElement() = runBlocking {
        assertEquals(listOf("하늘", null), userIsLost())
        assertEquals("하늘", userLeaksToNeighbor())
        assertEquals(listOf("하늘", "하늘", null), userIsCarried())
        assertEquals(listOf("바다", "하늘"), changeUser())
        assertEquals("하늘", withContext(Dispatchers.Default + LoginUser("하늘")) { currentUser.get() })
        assertEquals(null, currentUser.get())
    }

    @Test
    fun mdcNeedsAnElement() {
        assertEquals(listOf(null, "r-1"), requestIdInLogs())
        assertEquals(listOf(null, "결제"), putInsideCoroutine())
    }
}
