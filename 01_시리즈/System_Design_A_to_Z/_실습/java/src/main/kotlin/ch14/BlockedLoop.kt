package ch14

import kotlinx.coroutines.*
import kotlin.system.measureTimeMillis

/** 스레드 하나로 열 가지 일을 번갈아 해요. 기다리는 동안 자리를 비켜 주는 것과 안 비켜 주는 것을 견줘요. */
@OptIn(ExperimentalCoroutinesApi::class)
fun main() = runBlocking {
    val loop = Dispatchers.Default.limitedParallelism(1)          // 일하는 손이 하나뿐인 이벤트 루프 흉내
    // #region two
    val yields = measureTimeMillis {
        coroutineScope { repeat(10) { launch(loop) { delay(100) } } }          // 기다리며 비켜 줘요
    }
    val blocks = measureTimeMillis {
        coroutineScope { repeat(10) { launch(loop) { Thread.sleep(100) } } }   // 손을 쥔 채 기다려요
    }
    // #endregion
    println("비켜 주며 기다리기   ${yields / 10 * 10}ms")
    println("쥔 채 기다리기      ${blocks / 10 * 10}ms")
}
