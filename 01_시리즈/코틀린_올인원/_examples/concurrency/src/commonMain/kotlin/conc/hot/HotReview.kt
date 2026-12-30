// 핫 스트림 복습 — 퀴즈와 배달 추적
package conc.hot

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// region quiz-state
suspend fun quizState(): List<Int> = coroutineScope {
    val level = MutableStateFlow(1)
    val seen = async { level.take(3).toList() }
    yield()
    level.value = 2
    level.value = 3
    yield()
    level.value = 3
    yield()
    level.value = 4
    seen.await()
}
// endregion

// region quiz-shared
suspend fun quizShared(): Pair<List<Int>, List<Int>> = coroutineScope {
    val numbers = MutableSharedFlow<Int>(replay = 2)
    val early = async { numbers.take(4).toList() }
    yield()
    for (number in 1..3) numbers.emit(number)
    val late = async { numbers.take(3).toList() }
    yield()
    numbers.emit(4)
    early.await() to late.await()
}
// endregion

// region delivery-types
enum class Step(val label: String) { COOKING("조리 중"), ON_THE_WAY("배달 중"), ARRIVED("도착") }

data class DeliveryScreen(val step: Step = Step.COOKING, val distance: Int? = null, val favorite: Boolean = false)

interface DeliveryServer {
    /** 가게와 기사가 알려 주는 단계. 연결을 유지하는 데 돈이 든다 */
    fun steps(): Flow<Step>

    fun distances(): Flow<Int>
}
// endregion

// region delivery-model
class DeliveryModel(server: DeliveryServer, scope: CoroutineScope) {
    private val favorite = MutableStateFlow(false)

    val screen: StateFlow<DeliveryScreen> =
        combine(server.steps(), server.distances(), favorite) { step, distance, liked ->
            DeliveryScreen(step, distance.takeIf { step == Step.ON_THE_WAY }, liked)
        }.stateIn(scope, SharingStarted.WhileSubscribed(5.seconds), DeliveryScreen())

    fun toggleFavorite() = favorite.update { !it }
}
// endregion
