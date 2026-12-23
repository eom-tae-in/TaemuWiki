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
        assertEquals(cores, mostAtOnce(Dispatchers.Default))
        assertEquals(maxOf(64, cores), mostAtOnce(Dispatchers.IO))
        assertEquals(2, mostAtOnce(Dispatchers.Default.limitedParallelism(2), tasks = 20))
        assertEquals(100, mostAtOnce(Dispatchers.IO.limitedParallelism(100)))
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
