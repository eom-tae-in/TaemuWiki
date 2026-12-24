package study.ch28

import kotlinx.coroutines.*
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.*
import org.junit.jupiter.api.Assertions.assertEquals

/** runTest 안의 코루틴은 한 스레드에서 번갈아 돌아요. 스레드가 겹칠 때의 결함은 나오지 않아요. */
@TestMethodOrder(MethodOrderer.MethodName::class)
class RunTestIsOneThread {
    // #region points
    class Points { var total = 0; fun add() { total++ } }      // 결함: 스레드 둘이 함께 쓰면 잃어요

    private suspend fun addMany(points: Points, where: CoroutineDispatcher?) = coroutineScope {
        repeat(8) { launch(where ?: coroutineContext) { repeat(100_000) { points.add() } } }
    }
    @Test fun a_runTest_안에서만() = runTest {
        val points = Points()
        addMany(points, null)
        assertEquals(800_000, points.total)
    }
    @Test fun b_진짜_여러_스레드에서() = runTest {
        val points = Points()
        addMany(points, Dispatchers.Default)                   // 스레드 여러 개에 나눠요
        assertEquals(800_000, points.total)
    }
    // #endregion
}
