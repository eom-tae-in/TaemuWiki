// 노트: 17-02_inline_함수
package core.inlining

// region smallest
inline fun <T> logged(log: MutableList<String>, name: String, block: () -> T): T {
    log += "$name 시작"
    val result = block()
    log += "$name 끝"
    return result
}

fun makeTea(log: MutableList<String>): Int {
    val cups = logged(log, "차") {
        log += "물 붓기"
        2
    }
    return cups + 1
}
// endregion

// region expanded
fun makeTeaExpanded(log: MutableList<String>): Int {
    log += "차 시작"
    log += "물 붓기"
    val result = 2
    log += "차 끝"
    val cups = result
    return cups + 1
}
// endregion

// region own-names
fun ownNames(log: MutableList<String>): Int {
    val result = 10
    return logged(log, "계산") { result + 1 }
}
// endregion

// region function-value
fun withFunctionValue(log: MutableList<String>, block: () -> Int): Int = logged(log, "받은 값", block)
// endregion

// region evaluated-once
inline fun twice(value: Int, block: (Int) -> Unit) {
    block(value)
    block(value)
}

fun evaluatedOnce(log: MutableList<String>): List<String> {
    fun next(): Int {
        log += "계산"
        return 7
    }
    twice(next()) { log += "받음 $it" }
    return log
}
// endregion
