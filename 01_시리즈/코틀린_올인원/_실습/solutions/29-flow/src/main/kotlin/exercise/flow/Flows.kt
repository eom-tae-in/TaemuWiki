// 정답: Flow
package exercise.flow

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transformLatest

data class Page(val items: List<String>, val next: Int?)

/** 1. 1쪽부터 load로 불러와 항목을 하나씩 내보낸다. next가 null이면 끝난다. 받는 쪽이 멈추면 다음 쪽을 부르지 않는다 */
fun allItems(load: suspend (page: Int) -> Page): Flow<String> = flow {
    var next: Int? = 1
    while (next != null) {
        val page = load(next)
        page.items.forEach { emit(it) }
        next = page.next
    }
}

/** 2. 바로 앞 값과의 차이를 내보낸다. 첫 값에는 내보내지 않는다. 여러 번 수집해도 서로 섞이지 않는다 */
fun Flow<Int>.changes(): Flow<Int> = flow {
    var previous: Int? = null
    collect { value ->
        previous?.let { emit(value - it) }
        previous = value
    }
}

class ServerBusy : Exception("서버가 바빠요")

/**
 * 3. ServerBusy로 실패하면 100ms 쉬고 다시 수집한다. 다시 하는 것은 두 번까지다. 그래도 실패하면 saved를 차례로 내보내고 정상으로 끝난다.
 *
 * 다른 예외는 다시 해 보지 않고 지나보낸다. 성공, 실패, 취소 가운데 무엇으로 끝나든 onFinished를 한 번만 부른다.
 */
fun Flow<String>.orSaved(saved: List<String>, onFinished: () -> Unit): Flow<String> =
    retryWhen { cause, attempt ->
        val again = cause is ServerBusy && attempt < 2
        if (again) delay(100)
        again
    }
        .catch { e -> if (e is ServerBusy) emitAll(saved.asFlow()) else throw e }
        .onCompletion { onFinished() }

interface BellListener {
    fun onRing(visitor: String)

    fun onBroken(error: Exception)
}

class Doorbell {
    private val listeners = mutableListOf<BellListener>()
    val listenerCount get() = listeners.size

    fun register(listener: BellListener) { listeners += listener }

    fun unregister(listener: BellListener) { listeners -= listener }

    fun ring(visitor: String) = listeners.toList().forEach { it.onRing(visitor) }

    fun breakDown(error: Exception) = listeners.toList().forEach { it.onBroken(error) }
}

/** 4. 초인종을 누른 사람을 차례로 내보낸다. 받는 쪽이 느려도 잃지 않는다. 고장 나면 그 예외로 끝난다. 어떻게 끝나든 등록을 푼다 */
fun Doorbell.rings(): Flow<String> = callbackFlow {
    val listener = object : BellListener {
        override fun onRing(visitor: String) { trySend(visitor) }

        override fun onBroken(error: Exception) { close(error) }
    }
    register(listener)
    awaitClose { unregister(listener) }
}.buffer(Channel.UNLIMITED)

class WeatherUnavailable : Exception("날씨를 모르겠어요")

sealed interface Weather {
    data class Asking(val city: String) : Weather

    data class Known(val city: String, val degree: Int) : Weather

    data class Unknown(val city: String) : Weather
}

/**
 * 5. 고른 도시의 날씨를 묻는다. 묻기 전에 Asking, 답이 오면 Known, WeatherUnavailable로 실패하면 Unknown을 내보낸다.
 *
 * 도시를 바꾸면 앞의 물음을 취소한다. 같은 도시를 연달아 고르면 다시 묻지 않는다. 한 번 실패해도 다음 도시는 묻는다.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun weatherOf(cities: Flow<String>, ask: suspend (String) -> Int): Flow<Weather> =
    cities.distinctUntilChanged().transformLatest { city ->
        emit(Weather.Asking(city))
        val degree = try {
            ask(city)
        } catch (_: WeatherUnavailable) {
            emit(Weather.Unknown(city))
            return@transformLatest
        }
        emit(Weather.Known(city, degree))
    }
