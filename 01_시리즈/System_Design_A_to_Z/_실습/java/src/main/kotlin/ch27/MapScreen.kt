package ch27

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** 지도를 A 동네에서 B 동네로 옮겨요. A의 답이 늦게 와요. 화면에는 무엇이 남나요? */
suspend fun askServer(area: String): String {
    delay(if (area == "A") 300 else 50)                 // A는 느리고 B는 빨라요
    return "$area 동네의 대여소"
}

class Screen { @Volatile var shown = "비어 있음" }

// #region plain
/** 답이 오는 대로 그려요. */
fun CoroutineScope.drawWhenArrived(area: String, screen: Screen) = launch {
    screen.shown = askServer(area)
}
// #endregion

// #region number
/** 물을 때 번호를 매기고, 가장 최근에 물은 것의 답만 그려요. */
class Numbered(private val scope: CoroutineScope, private val screen: Screen) {
    private var latest = 0
    fun move(area: String) {
        val mine = ++latest
        scope.launch {
            val answer = askServer(area)
            if (mine == latest) screen.shown = answer   // 옛 요청의 답은 버려요
        }
    }
}
// #endregion

// #region cancel
/** 새 곳으로 옮기면 앞의 요청을 취소해요. */
suspend fun drawLatest(moves: Flow<String>, screen: Screen) =
    moves.collectLatest { area -> screen.shown = askServer(area) }
// #endregion

fun main() = runBlocking {
    val s1 = Screen(); drawWhenArrived("A", s1); delay(100); drawWhenArrived("B", s1); delay(400)
    println("오는 대로 그리기      B를 보고 있는데 화면은: ${s1.shown}")
    val s2 = Screen(); val n = Numbered(this, s2); n.move("A"); delay(100); n.move("B"); delay(400)
    println("번호가 맞는 것만      B를 보고 있는데 화면은: ${s2.shown}")
    val s3 = Screen(); val job = launch { drawLatest(flow { emit("A"); delay(100); emit("B") }, s3) }; job.join()
    println("앞의 요청 취소하기    B를 보고 있는데 화면은: ${s3.shown}")
}
