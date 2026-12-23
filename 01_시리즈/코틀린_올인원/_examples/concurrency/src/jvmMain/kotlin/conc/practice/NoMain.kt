// 노트: 34-01_플랫폼별_코루틴_연동 — 메인 스레드가 없는 프로그램에서 Main을 찾아요
package conc.practice

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

// region no-main
fun main() = runBlocking<Unit> {
    launch(Dispatchers.Main) { println("화면 고치기") }
}
// endregion
