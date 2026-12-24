import java.util.UUID
import kotlin.random.Random
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue
import kotlinx.coroutines.*

/** 손님 앱: 대여 하나에 키 하나, 모두 합쳐 정해진 시간까지만, 끝내 모르면 "확인 중". */
sealed interface Reply {
    data class Approved(val id: String) : Reply
    data class Refused(val reason: String) : Reply
    data object TryLater : Reply                       // 503, IN_PROGRESS, OUTCOME_UNKNOWN
}
sealed interface Screen {
    data class Rented(val id: String) : Screen
    data class NotRented(val reason: String) : Screen
    data class Checking(val key: String) : Screen      // 실패가 아니에요
}

// #region rent
suspend fun rent(key: String, budget: Duration,
                 send: suspend (String) -> Reply): Screen =
    withTimeoutOrNull(budget) {                        // 모두 합쳐 여기까지만
        var wait = 200L
        var screen: Screen? = null
        while (screen == null) {
            val reply = withTimeoutOrNull(1.seconds) { send(key) }
            when (reply) {
                is Reply.Approved -> screen = Screen.Rented(reply.id)
                is Reply.Refused -> screen = Screen.NotRented(reply.reason)
                Reply.TryLater, null -> {              // 거절이 아니면 같은 키로 다시
                    delay(Random.nextLong(wait + 1))
                    wait = minOf(wait * 2, 1600L)
                }
            }
        }
        screen
    } ?: Screen.Checking(key)                          // 아직 몰라요
// #endregion

fun main() = runBlocking {
    suspend fun show(name: String, budget: Duration, answers: List<suspend () -> Reply>) {
        val keys = mutableListOf<String>()
        val (screen, time) = measureTimedValue {
            rent("rental-1", budget) { key -> keys += key; answers.getOrElse(keys.size - 1) { answers.last() }() }
        }
        println("  $name: 화면 $screen, 부른 수 ${keys.size}, 쓴 키 ${keys.toSet().size}개, ${(time.inWholeMilliseconds / 100) / 10.0}초")
    }
    val silent: suspend () -> Reply = { delay(60.seconds); Reply.TryLater }
    show("응답을 한 번 잃고 다시 보냄", 5.seconds, listOf(silent, { Reply.Approved("R1") }))
    show("이미 나간 자전거", 5.seconds, listOf({ Reply.Refused("BIKE_UNAVAILABLE") }))
    show("서버가 끝내 답이 없음", 3.seconds, listOf(silent))
}
