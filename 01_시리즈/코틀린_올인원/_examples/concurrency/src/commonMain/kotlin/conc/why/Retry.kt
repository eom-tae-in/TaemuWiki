// 같은 일을 콜백과 중단 함수로 (노트 24-01_비동기_프로그래밍의_어려움)
package conc.why

import conc.basics.EventLoop
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

class NetworkError(message: String) : Exception(message)

// region callback-client
class CallbackWeather(private val loop: EventLoop, private var failures: Int = 0) {
    fun temperature(city: String, onDone: (Result<Int>) -> Unit) = loop.post {
        if (failures-- > 0) onDone(Result.failure(NetworkError("$city: 응답 없음")))
        else onDone(Result.success(city.length * 10))
    }
}
// endregion

// region callback-retry
fun temperatureWithRetry(
    weather: CallbackWeather,
    city: String,
    attemptsLeft: Int,
    onDone: (Result<Int>) -> Unit,
) {
    weather.temperature(city) { result ->
        if (result.isSuccess || attemptsLeft == 1) {
            onDone(result)
        } else {
            temperatureWithRetry(weather, city, attemptsLeft - 1, onDone)
        }
    }
}
// endregion

// region callback-both
fun warmerCity(
    weather: CallbackWeather,
    first: String,
    second: String,
    onDone: (Result<String>) -> Unit,
) {
    val arrived = mutableMapOf<String, Int>()
    var finished = false

    fun receive(city: String, result: Result<Int>) {
        if (finished) return
        val degrees = result.getOrElse { error ->
            finished = true
            return onDone(Result.failure(error))
        }
        arrived[city] = degrees
        if (arrived.size == 2) {
            finished = true
            onDone(Result.success(arrived.maxBy { it.value }.key))
        }
    }
    weather.temperature(first) { receive(first, it) }
    weather.temperature(second) { receive(second, it) }
}
// endregion

// region suspend-client
class Weather(private var failures: Int = 0) {
    suspend fun temperature(city: String): Int {
        delay(100)
        if (failures-- > 0) throw NetworkError("$city: 응답 없음")
        return city.length * 10
    }
}
// endregion

// region suspend-retry
suspend fun temperatureWithRetry(weather: Weather, city: String, attempts: Int): Int {
    for (attempt in 1..<attempts) {
        try {
            return weather.temperature(city)
        } catch (error: NetworkError) {
            println("$attempt 번째 실패, 다시 해 볼게요")
        }
    }
    return weather.temperature(city)
}
// endregion

// region suspend-both
suspend fun warmerCity(weather: Weather, first: String, second: String): String = coroutineScope {
    val firstDegrees = async { weather.temperature(first) }
    val secondDegrees = async { weather.temperature(second) }
    if (firstDegrees.await() >= secondDegrees.await()) first else second
}
// endregion
