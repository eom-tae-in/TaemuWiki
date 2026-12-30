// Result와 runCatching (노트 19-05_Result와_runCatching)
@file:Suppress("RETURN_VALUE_NOT_USED") // 결과를 버리는 모습을 일부러 보여 주는 예제

package core.failures

import kotlin.coroutines.cancellation.CancellationException

// region smallest
fun readPort(text: String): Result<Int> = runCatching { text.trim().toInt() }

fun portOrDefault(text: String): Int = readPort(text).getOrElse { 8080 }
// endregion

// region take-out
fun explainPort(text: String): String = readPort(text).fold(
    onSuccess = { port -> "포트 $port" },
    onFailure = { error -> "못 읽었어요 (${error::class.simpleName})" },
)
// endregion

// region chain
fun shareEach(totalText: String, people: Int): Result<Int> = runCatching { totalText.toInt() }
    .mapCatching { total ->
        require(people > 0) { "사람이 없어요" }
        total / people
    }
// endregion

// region map-throws
fun mapDoesNotCatch(): String = try {
    runCatching { 5 }.map { error("map 안의 실패") }
    "Result로 감쌌어요"
} catch (e: IllegalStateException) {
    "밖으로 나왔어요"
}
// endregion

// region recover
fun priceOf(text: String): Result<Int> = runCatching { text.toInt() }
    .recoverCatching { text.removeSuffix("원").toInt() }
// endregion

// region too-wide
fun swallowsCancellation(): String = runCatching<String> { throw CancellationException("그만해 주세요") }
    .getOrElse { "계속할게요 (${it::class.simpleName})" }

fun swallowsUnfinished(): Boolean = runCatching { TODO() }.isFailure
// endregion

// region narrow
inline fun <T> resultOf(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
// endregion
