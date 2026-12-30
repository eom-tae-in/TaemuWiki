@file:OptIn(ExperimentalCoroutinesApi::class)

package conc.cases

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class CasesTest {
    @Test
    fun closedScreensKeepAsking() = runTest {
        val (leaked, fixed) = withContext(Dispatchers.Default) {
            askedAfterClosing(30, ::LeakyBoard) to askedAfterClosing(30, ::Board)
        }
        println("닫은 뒤 200ms 동안: 새는 화면 $leaked, 고친 화면 $fixed")
        assertTrue(leaked > 0, "새는 화면이 묻지 않았어요: $leaked")
        assertEquals(0, fixed, "고친 화면이 닫은 뒤에도 물었어요(새는 화면은 $leaked)")
    }

    private fun TestScope.typing(words: List<String>, typed: (String) -> Unit) {
        backgroundScope.launch { for (word in words) { typed(word); delay(100.milliseconds) } }
        advanceUntilIdle()
        testScheduler.advanceTimeBy(3_000)
    }

    @Test
    fun typingFlashesErrors() = runTest {
        val log = mutableListOf<String>()
        val box = SearchBox(backgroundScope) { log += "${currentTime}ms $it" }
        typing(listOf("라", "라떼", "라떼 톨"), box::typed)
        println(log)
        assertEquals(3, log.size)
        assertTrue(log[0].startsWith("100ms 오류") && log[1].startsWith("200ms 오류"))
        assertEquals("500ms 라떼 톨 결과", log[2])
    }

    @Test
    fun rethrowingHidesTimeouts() = runTest {
        val log = mutableListOf<String>()
        val box = RethrowingSearchBox(backgroundScope) { log += "${currentTime}ms $it" }
        typing(listOf("라", "라떼"), box::typed)
        assertEquals(listOf("400ms 라떼 결과"), log)
        log.clear()
        typing(listOf("전부"), box::typed)
        assertEquals(emptyList(), log)
    }

    @Test
    fun checkingKeepsTimeouts() = runTest {
        val log = mutableListOf<String>()
        val box = CheckingSearchBox(backgroundScope) { log += it }
        typing(listOf("라", "라떼"), box::typed)
        assertEquals(listOf("라떼 결과"), log)
        log.clear()
        typing(listOf("전부"), box::typed)
        println(log)
        assertEquals(1, log.size)
        assertTrue(log.single().startsWith("오류: Timed out"))
    }

    // region cancel-test
    @Test
    fun cancelledSearchSaysNothing() = runTest {
        val said = mutableListOf<String>()
        val search = launch { searchChecking("라떼") { said += it } }
        delay(100.milliseconds)
        search.cancelAndJoin()
        assertEquals(emptyList(), said)   // 취소했으면 결과도 오류도 없어야 한다
    }
    // endregion

    @Test
    fun threePressesShowOneToast() = runTest {
        val cart = CartModel()
        assertEquals(listOf("담았어요"), toastsAfterThreePresses(cart.message) { cart.add() })
        val clearing = ClearingCartModel()
        assertEquals(listOf("담았어요"), toastsAfterThreePresses(clearing.message) { clearing.add() })
        val shared = SharedCartModel()
        assertEquals(3, toastsAfterThreePresses(shared.messages) { shared.add() }.size)
    }

    @Test
    fun sharedFlowForgetsWhileAway() = runTest {
        val shared = SharedCartModel()
        shared.add()   // 화면이 없을 때 담았다
        val seen = mutableListOf<String>()
        backgroundScope.launch { shared.messages.collect { seen += it } }
        delay(100.milliseconds)
        assertEquals(emptyList(), seen)
    }

    // region numbered-test
    @Test
    fun everyPressShowsAToast() = runTest {
        val cart = NumberedCartModel()
        cart.add()   // 화면이 아직 없을 때도
        val shown = mutableListOf<Int>()
        backgroundScope.launch {
            cart.toasts.collect { toasts -> toasts.firstOrNull()?.let { shown += it.id; cart.shown(it) } }
        }
        repeat(2) { cart.add() }
        delay(100.milliseconds)
        assertEquals(listOf(1, 2, 3), shown)
    }
    // endregion

    @Test
    fun misplacedSupervisorStopsEveryone() = runTest {
        val album = Album(broken = setOf("고양이"))
        uploadAll(album, listOf("바다", "고양이", "노을")).join()
        assertEquals(emptyList(), album.uploaded)
        val fixed = Album(broken = setOf("고양이"))
        uploadAllSupervised(fixed, listOf("바다", "고양이", "노을")).join()
        assertEquals(listOf("바다", "노을"), fixed.uploaded)
        assertEquals(listOf("고양이 파일이 깨졌어요"), fixed.errors)
        println("틀린 곳 ${album.uploaded} ${album.errors}, 고친 곳 ${fixed.uploaded} ${fixed.errors}")
    }

    private suspend fun TestScope.afterLogout(start: CoroutineScope.(Album, List<String>) -> Job): Pair<Int, List<String>> {
        val album = Album()
        val account = CoroutineScope(backgroundScope.coroutineContext + SupervisorJob())
        account.start(album, listOf("바다", "노을"))
        runCurrent()
        val attached = account.running()
        account.cancel()   // 로그아웃
        delay(500.milliseconds)
        return attached to album.uploaded
    }

    @Test
    fun logoutDoesNotReachTheUpload() = runTest {
        assertEquals(0 to listOf("바다", "노을"), afterLogout { album, photos -> uploadAll(album, photos) })
        val (attached, uploaded) = afterLogout { album, photos -> uploadAllSupervised(album, photos) }
        println("붙어 있는 코루틴 $attached")
        assertEquals(emptyList(), uploaded)
    }
}
