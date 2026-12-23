package conc.why

import conc.basics.EventLoop
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class RetryTest {
    private fun <T> collect(start: (EventLoop, (Result<T>) -> Unit) -> Unit): List<Result<T>> {
        val results = mutableListOf<Result<T>>()
        val loop = EventLoop()
        start(loop) { results += it }
        loop.run()
        return results
    }

    @Test
    fun callbackRetryIsRecursive() {
        val twice = collect<Int> { loop, done -> temperatureWithRetry(CallbackWeather(loop, failures = 2), "서울", 3, done) }
        assertEquals(listOf(20), twice.map { it.getOrThrow() })
        val always = collect<Int> { loop, done -> temperatureWithRetry(CallbackWeather(loop, failures = 9), "서울", 3, done) }
        assertIs<NetworkError>(always.single().exceptionOrNull())
    }

    @Test
    fun callbackBothAnswersOnce() {
        val good = collect<String> { loop, done -> warmerCity(CallbackWeather(loop), "부산", "제주도", done) }
        assertEquals("제주도", good.single().getOrThrow())
        val bothFail = collect<String> { loop, done -> warmerCity(CallbackWeather(loop, failures = 2), "부산", "제주도", done) }
        assertIs<NetworkError>(bothFail.single().exceptionOrNull())
    }

    @Test
    fun suspendVersionIsPlainCode() = runTest {
        assertEquals(20, temperatureWithRetry(Weather(failures = 2), "서울", 3))
        assertFailsWith<NetworkError> { temperatureWithRetry(Weather(failures = 9), "서울", 3) }
    }

    @Test
    fun suspendBothTakesOneTrip() = runTest {
        assertEquals("제주도", warmerCity(Weather(), "부산", "제주도"))
        assertEquals(100, currentTime)
        assertFailsWith<NetworkError> { warmerCity(Weather(failures = 1), "부산", "제주도") }
    }
}
