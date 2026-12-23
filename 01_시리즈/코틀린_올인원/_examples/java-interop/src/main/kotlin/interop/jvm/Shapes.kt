// 노트: 40-03_코틀린_구성_요소와_JVM_표현
package interop.jvm

// region top-level
const val LIMIT = 5
var visits = 0
fun String.shout(): String = "$this!"
// endregion

// region signatures
fun countOr(given: Int?, fallback: Int = 0): Int = given ?: fallback
fun join(vararg parts: String): String = parts.joinToString()
fun fail(): Nothing = error("멈춤")
suspend fun fetch(id: Int): String = "책 $id"
// endregion

// region classes
object Registry { fun size(): Int = 0 }

data class Point(val x: Int, val y: Int)

sealed interface State
data object Idle : State
class Busy(val jobs: Int) : State
// endregion

// region screen
class Screen {
    lateinit var title: String
    val width: Int by lazy { 80 }
    internal fun refresh() {}
}
// endregion
