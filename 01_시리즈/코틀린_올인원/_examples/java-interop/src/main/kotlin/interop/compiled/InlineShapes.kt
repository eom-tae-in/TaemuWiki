// 노트: 17-07_inline_함수의_JVM_바이트코드(심화)
package interop.compiled

// region functions
fun repeatPlain(times: Int, action: (Int) -> Unit) {
    for (index in 0 until times) action(index)
}

inline fun repeatInlined(times: Int, action: (Int) -> Unit) {
    for (index in 0 until times) action(index)
}
// endregion

// region callers
fun sumPlain(times: Int): Int {
    var sum = 0
    repeatPlain(times) { sum += it }
    return sum
}

fun sumInlined(times: Int): Int {
    var sum = 0
    repeatInlined(times) { sum += it }
    return sum
}
// endregion

// region reified
inline fun <reified T> Any.isA(): Boolean = this is T
fun isText(value: Any): Boolean = value.isA<String>()
// endregion

// region crash
inline fun <T> labeled(name: String, block: () -> T): T {
    check(name.isNotEmpty()) { "이름이 비었어요" }
    return block()
}

fun crashInside(): Int = labeled("") { 1 }
fun crashInLambda(): Int = labeled("계산") { "열".toInt() }
// endregion
