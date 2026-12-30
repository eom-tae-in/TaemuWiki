package clock

import kotlin.time.Clock

// region wasi
/** 옆에 자바스크립트가 없다. js("…")를 적으면 컴파일되지 않는다 */
fun main() {
    println("WASI: ${signAt(Clock.System.now())}")
}
// endregion
