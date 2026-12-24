@file:OptIn(ExperimentalWasmJsInterop::class)

package clock

import kotlin.time.Clock

// region js
/** 자바스크립트가 옆에 있으니 물어볼 수 있다 */
fun runtimeName(): String =
    js("typeof window === 'undefined' ? 'Node.js' : '브라우저'")

fun main() {
    println("${runtimeName()}: ${signAt(Clock.System.now())}")
}
// endregion
