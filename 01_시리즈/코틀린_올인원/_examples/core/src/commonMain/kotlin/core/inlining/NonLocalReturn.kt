// 노트: 17-03_비지역_반환
package core.inlining

// region smallest
fun firstNegative(numbers: List<Int>): Int? {
    numbers.forEach { number ->
        if (number < 0) return number
    }
    return null
}
// endregion

// region three-returns
fun outerReturn(numbers: List<Int>): String {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 0) return "함수가 끝남 $seen"
        seen += it
    }
    return "끝까지 $seen"
}

fun labelReturn(numbers: List<Int>): String {
    val seen = mutableListOf<Int>()
    numbers.forEach {
        if (it == 0) return@forEach
        seen += it
    }
    return "끝까지 $seen"
}

fun anonymousReturn(numbers: List<Int>): String {
    val seen = mutableListOf<Int>()
    numbers.forEach(fun(number: Int) {
        if (number == 0) return
        seen += number
    })
    return "끝까지 $seen"
}
// endregion

// region break-continue
fun collectUntilZero(numbers: List<Int>): List<Int> {
    val result = mutableListOf<Int>()
    for (number in numbers) {
        val positive = number.takeIf { it >= 0 } ?: run {
            result += -1
            continue
        }
        positive.let {
            if (it == 0) break
            result += it
        }
    }
    return result
}
// endregion

// region skips-the-rest
fun leaveLogged(log: MutableList<String>): String {
    logged(log, "일") {
        return "중간에 나감"
    }
}
// endregion

// region with-finally
inline fun <T> loggedSafely(log: MutableList<String>, name: String, block: () -> T): T {
    log += "$name 시작"
    try {
        return block()
    } finally {
        log += "$name 끝"
    }
}

fun leaveSafely(log: MutableList<String>): String {
    loggedSafely(log, "일") {
        return "중간에 나감"
    }
}
// endregion
